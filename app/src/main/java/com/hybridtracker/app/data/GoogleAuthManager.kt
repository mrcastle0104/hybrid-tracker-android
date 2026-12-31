package com.hybridtracker.app.data

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import android.util.Base64
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.hybridtracker.app.BuildConfig
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.security.MessageDigest
import java.util.UUID

data class GoogleAccountInfo(
    val googleSubject: String,
    val email: String,
    val displayName: String,
    val photoUrl: String,
    val idToken: String
)

class GoogleAuthManager(private val appContext: Context) {

    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getWebClientId(): String {
        val saved = prefs.getString(KEY_WEB_CLIENT_ID, "").orEmpty().trim()
        return saved.ifBlank { BuildConfig.GOOGLE_WEB_CLIENT_ID.trim() }
    }

    fun saveWebClientId(clientId: String) {
        prefs.edit().putString(KEY_WEB_CLIENT_ID, clientId.trim().replace("\n", "").replace(" ", "")).apply()
    }

    /**
     * Reads the live SHA-1 fingerprint of the currently installed APK's signing certificate
     * so users can copy it directly into Google Cloud / Firebase Console.
     */
    fun getAppSigningSha1(): String {
        return runCatching {
            val pm = appContext.packageManager
            val certBytes: ByteArray? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = pm.getPackageInfo(appContext.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                val sigs = info.signingInfo?.apkContentsSigners ?: info.signingInfo?.signingCertificateHistory
                sigs?.firstOrNull()?.toByteArray()
            } else {
                @Suppress("DEPRECATION")
                val info = pm.getPackageInfo(appContext.packageName, PackageManager.GET_SIGNATURES)
                @Suppress("DEPRECATION")
                info.signatures?.firstOrNull()?.toByteArray()
            }
            if (certBytes == null) return@runCatching "Unavailable"
            val digest = MessageDigest.getInstance("SHA-1").digest(certBytes)
            digest.joinToString(":") { "%02X".format(it) }
        }.getOrDefault("Unavailable")
    }

    suspend fun signInWithGoogle(context: Context, explicitClientId: String? = null): Result<GoogleAccountInfo> {
        val clientId = (explicitClientId ?: getWebClientId())
            .trim()
            .replace("\n", "")
            .replace(" ", "")
        if (clientId.isBlank() || !clientId.endsWith(".apps.googleusercontent.com")) {
            return Result.failure(
                IllegalStateException(
                    "Enter your Google Web OAuth Client ID (*.apps.googleusercontent.com) in Google SSO Setup first."
                )
            )
        }

        // Credential Manager requires the real Activity context (not a Compose ContextThemeWrapper)
        val activity = context.findActivity()
            ?: return Result.failure(IllegalStateException("Could not resolve Activity context for Google Sign-In."))

        val credentialManager = CredentialManager.create(activity)
        val nonce = sha256Hex(UUID.randomUUID().toString())

        // Attempt 1: Explicit "Sign in with Google" bottom sheet
        val primaryAttempt = runCatching {
            val option = GetSignInWithGoogleOption.Builder(clientId)
                .setNonce(nonce)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(option)
                .build()
            val response = credentialManager.getCredential(request = request, context = activity)
            parseGoogleCredential(response.credential)
        }
        if (primaryAttempt.isSuccess) return primaryAttempt

        val primaryErr = primaryAttempt.exceptionOrNull()
        val primaryMsg = formatCredentialError(primaryErr)

        // If the user explicitly pressed Back/dismissed, don't immediately re-prompt
        if (primaryErr is GetCredentialCancellationException && isTrueUserDismissal(primaryErr)) {
            return Result.failure(IllegalStateException(primaryMsg))
        }

        // Attempt 2: Fallback to GetGoogleIdOption (handles One Tap / Play Services quirks)
        val fallbackAttempt = runCatching {
            val option = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(clientId)
                .setAutoSelectEnabled(false)
                .setNonce(nonce)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(option)
                .build()
            val response = credentialManager.getCredential(request = request, context = activity)
            parseGoogleCredential(response.credential)
        }
        if (fallbackAttempt.isSuccess) return fallbackAttempt

        val fallbackErr = fallbackAttempt.exceptionOrNull()
        val bestMsg = formatCredentialError(primaryErr ?: fallbackErr)
        return Result.failure(IllegalStateException(bestMsg))
    }

    private fun parseGoogleCredential(credential: androidx.credentials.Credential): GoogleAccountInfo {
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
            val idToken = googleCred.idToken
            val sub = extractJwtSubject(idToken).ifBlank { googleCred.id }
            val email = googleCred.id
            val displayName = googleCred.displayName?.takeIf { it.isNotBlank() }
                ?: email.substringBefore("@").ifBlank { "Google Athlete" }
            val photoUrl = googleCred.profilePictureUri?.toString().orEmpty()

            return GoogleAccountInfo(
                googleSubject = sub,
                email = email,
                displayName = displayName,
                photoUrl = photoUrl,
                idToken = idToken
            )
        }
        error("Unexpected credential type: ${credential.type}")
    }

    private fun isTrueUserDismissal(err: GetCredentialCancellationException): Boolean {
        val raw = err.errorMessage?.toString().orEmpty()
        // Play Services attaches error codes like [28444] or "Developer console" when it's a config error, not user tap-away
        if (raw.contains("28444") ||
            raw.contains("Developer", ignoreCase = true) ||
            raw.contains("console", ignoreCase = true) ||
            raw.contains("client", ignoreCase = true) ||
            raw.contains("10:", ignoreCase = true) ||
            raw.contains("16:", ignoreCase = true)
        ) {
            return false
        }
        return raw.contains("cancelled by the user", ignoreCase = true) ||
            raw.contains("canceled by the user", ignoreCase = true)
    }

    private fun formatCredentialError(err: Throwable?): String {
        if (err == null) return "Google Sign-In failed (unknown error)"
        val raw = when (err) {
            is GetCredentialException -> err.errorMessage?.toString()?.takeIf { it.isNotBlank() } ?: err.message.orEmpty()
            else -> err.message.orEmpty()
        }
        val typeTag = err::class.java.simpleName

        return when {
            raw.contains("28444") || raw.contains("Developer console", ignoreCase = true) || raw.contains("10:") ->
                "OAuth config mismatch ($raw). Verify: (1) You pasted the WEB Client ID (not Android Client ID), (2) Both Android & Web OAuth clients are in the same GCP/Firebase project, (3) SHA-1 matches this app, and (4) Your Gmail is listed under OAuth Audience → Test users."
            err is NoCredentialException ->
                "No Google credential available ($raw). Make sure you are signed into a Google account on this phone and that package '${appContext.packageName}' + SHA-1 are registered in your project."
            err is GetCredentialCancellationException && raw.isNotBlank() ->
                "Google Sign-In cancelled ($raw). If you didn't dismiss the sheet, check that you pasted the WEB Client ID (not Android Client ID) and added your Gmail under OAuth Test users."
            err is GetCredentialCancellationException ->
                "Google Sign-In cancelled ($typeTag). If no Google account picker appeared, double-check you pasted the WEB Client ID (not Android Client ID), wait 2–3 min for SHA-1 propagation, and ensure your Gmail is a Test user on the OAuth consent screen."
            else ->
                "Google Sign-In failed ($typeTag): ${raw.ifBlank { "Unknown error" }}"
        }
    }

    suspend fun clearCredentialState(context: Context) {
        runCatching {
            val cm = CredentialManager.create(context.findActivity() ?: context)
            cm.clearCredentialState(ClearCredentialStateRequest())
        }
    }

    private fun Context.findActivity(): Activity? {
        var cur: Context? = this
        while (cur is ContextWrapper) {
            if (cur is Activity) return cur
            cur = cur.baseContext
        }
        return cur as? Activity
    }

    companion object {
        private const val PREFS_NAME = "hybrid_sso_prefs"
        private const val KEY_WEB_CLIENT_ID = "google_web_client_id"

        fun sha256Hex(input: String): String {
            val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
            return bytes.joinToString("") { "%02x".format(it) }
        }

        fun extractJwtSubject(jwt: String): String {
            return runCatching {
                val parts = jwt.split(".")
                if (parts.size < 2) return@runCatching ""
                val payloadBytes = Base64.decode(parts[1], Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
                val obj = JsonStateCodec.json.parseToJsonElement(String(payloadBytes, Charsets.UTF_8)).jsonObject
                obj["sub"]?.jsonPrimitive?.contentOrNull.orEmpty()
            }.getOrDefault("")
        }
    }
}
