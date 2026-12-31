package com.hybridtracker.app.data

import com.hybridtracker.app.model.FirebaseSyncConfig
import com.hybridtracker.app.model.UserAppState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.time.Instant
import java.util.concurrent.TimeUnit

data class CloudAuthResult(
    val uid: String,
    val email: String,
    val idToken: String,
    val refreshToken: String
)

data class CloudStateSnapshot(
    val payload: String,
    val lastModified: Long
)

/**
 * Optional Firebase Auth + Firestore Cloud Sync compatible with the exact Firestore path
 * from power-cardio-trainer (`users/{uid}/hybridTracker/state`) and lastModified Overwrite Guard.
 */
class FirebaseCloudSyncClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun signInWithEmailPassword(
        apiKey: String,
        email: String,
        password: String,
        createAccount: Boolean
    ): Result<CloudAuthResult> = withContext(Dispatchers.IO) {
        runCatching {
            val endpoint = if (createAccount) "accounts:signUp" else "accounts:signInWithPassword"
            val url = "https://identitytoolkit.googleapis.com/v1/$endpoint?key=${apiKey.trim()}"
            val payload = buildJsonObject {
                put("email", email.trim())
                put("password", password)
                put("returnSecureToken", true)
            }.toString()

            val req = Request.Builder()
                .url(url)
                .post(payload.toRequestBody(jsonMediaType))
                .build()

            client.newCall(req).execute().use { resp ->
                val txt = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val errMsg = runCatching {
                        JsonStateCodec.json.parseToJsonElement(txt)
                            .jsonObject["error"]?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull
                    }.getOrNull() ?: "HTTP ${resp.code}"
                    error("Firebase Auth failed: $errMsg")
                }
                val o = JsonStateCodec.json.parseToJsonElement(txt).jsonObject
                CloudAuthResult(
                    uid = o["localId"]!!.jsonPrimitive.content,
                    email = o["email"]?.jsonPrimitive?.contentOrNull ?: email.trim(),
                    idToken = o["idToken"]!!.jsonPrimitive.content,
                    refreshToken = o["refreshToken"]?.jsonPrimitive?.contentOrNull.orEmpty()
                )
            }
        }
    }

    /**
     * Exchanges a Google OIDC ID Token from Android Credential Manager for a Firebase Auth session
     * so users signed in with Google SSO sync directly to `users/{uid}/hybridTracker/state`.
     */
    suspend fun signInWithGoogleIdToken(
        apiKey: String,
        googleIdToken: String
    ): Result<CloudAuthResult> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "https://identitytoolkit.googleapis.com/v1/accounts:signInWithIdp?key=${apiKey.trim()}"
            val encodedToken = java.net.URLEncoder.encode(googleIdToken, "UTF-8")
            val payload = buildJsonObject {
                put("postBody", "id_token=$encodedToken&providerId=google.com")
                put("requestUri", "http://localhost")
                put("returnIdpCredential", true)
                put("returnSecureToken", true)
            }.toString()

            val req = Request.Builder()
                .url(url)
                .post(payload.toRequestBody(jsonMediaType))
                .build()

            client.newCall(req).execute().use { resp ->
                val txt = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val errMsg = runCatching {
                        JsonStateCodec.json.parseToJsonElement(txt)
                            .jsonObject["error"]?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull
                    }.getOrNull() ?: "HTTP ${resp.code}"
                    error("Firebase Google Auth failed: $errMsg")
                }
                val o = JsonStateCodec.json.parseToJsonElement(txt).jsonObject
                CloudAuthResult(
                    uid = o["localId"]!!.jsonPrimitive.content,
                    email = o["email"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    idToken = o["idToken"]!!.jsonPrimitive.content,
                    refreshToken = o["refreshToken"]?.jsonPrimitive?.contentOrNull.orEmpty()
                )
            }
        }
    }

    suspend fun pullState(config: FirebaseSyncConfig): Result<CloudStateSnapshot?> =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = firestoreDocUrl(config.projectId, config.uid)
                val req = Request.Builder()
                    .url(url)
                    .header("Authorization", "Bearer ${config.idToken}")
                    .get()
                    .build()

                client.newCall(req).execute().use { resp ->
                    if (resp.code == 404) return@runCatching null
                    val txt = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) error("Firestore pull failed: HTTP ${resp.code}")
                    val fields = JsonStateCodec.json.parseToJsonElement(txt)
                        .jsonObject["fields"]?.jsonObject ?: return@runCatching null
                    val payload = fields["payload"]?.jsonObject?.get("stringValue")?.jsonPrimitive?.contentOrNull
                        ?: return@runCatching null
                    val lm = fields["lastModified"]?.jsonObject?.let { lmObj ->
                        lmObj["integerValue"]?.jsonPrimitive?.contentOrNull?.toLongOrNull()
                            ?: lmObj["doubleValue"]?.jsonPrimitive?.doubleOrNull?.toLong()
                    } ?: 0L
                    CloudStateSnapshot(payload = payload, lastModified = lm)
                }
            }
        }

    suspend fun pushState(config: FirebaseSyncConfig, state: UserAppState): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = firestoreDocUrl(config.projectId, config.uid)
                // Strip auth tokens from synced payload for security
                val sanitized = state.copy(
                    firebase = state.firebase.copy(idToken = "", refreshToken = "")
                )
                val rawPayload = JsonStateCodec.encodeState(sanitized)
                val body = buildJsonObject {
                    putJsonObject("fields") {
                        putJsonObject("payload") { put("stringValue", rawPayload) }
                        putJsonObject("lastModified") { put("integerValue", state.lastModified.toString()) }
                        putJsonObject("updatedAt") { put("stringValue", Instant.now().toString()) }
                    }
                }.toString()

                val req = Request.Builder()
                    .url(url)
                    .header("Authorization", "Bearer ${config.idToken}")
                    .patch(body.toRequestBody(jsonMediaType))
                    .build()

                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("Firestore push failed: HTTP ${resp.code}")
                }
                Unit
            }
        }

    private fun firestoreDocUrl(projectId: String, uid: String): String =
        "https://firestore.googleapis.com/v1/projects/${projectId.trim()}/databases/(default)/documents/users/$uid/hybridTracker/state"
}
