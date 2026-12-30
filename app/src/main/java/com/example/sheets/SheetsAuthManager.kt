package com.example.sheets

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Task
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

object SheetsAuthManager {
    const val SCOPE_SHEETS = "https://www.googleapis.com/auth/spreadsheets"
    const val SCOPE_DRIVE_FILE = "https://www.googleapis.com/auth/drive.file"

    private val requestedScopes = listOf(
        Scope(SCOPE_SHEETS),
        Scope(SCOPE_DRIVE_FILE)
    )

    // Keep short-lived OAuth bearer tokens strictly in memory (never written to disk).
    @Volatile
    private var cachedAccessToken: String? = null

    fun currentInMemoryToken(): String? = cachedAccessToken

    fun setAccessToken(token: String?) {
        cachedAccessToken = token?.takeIf { it.isNotBlank() }
    }

    fun clearInMemoryToken() {
        cachedAccessToken = null
    }

    fun isPlayServicesAvailable(context: Context): Boolean {
        val status = GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context)
        return status == ConnectionResult.SUCCESS
    }

    fun describeAuthError(error: Throwable): String {
        if (error is ApiException) {
            return when (error.statusCode) {
                CommonStatusCodes.DEVELOPER_ERROR ->
                    "Google Account OAuth doesn't match this APK's signing key (code 10). Add this build's SHA-1 in Google Cloud Console, or use Fixed Sheet & Web App mode."
                CommonStatusCodes.NETWORK_ERROR ->
                    "Network error while connecting to Google Account. Check your internet connection and try again."
                CommonStatusCodes.SIGN_IN_REQUIRED ->
                    "Please sign in to a Google Account on this device and try again."
                CommonStatusCodes.TIMEOUT ->
                    "Google authorization timed out. Please try again."
                CommonStatusCodes.API_NOT_CONNECTED,
                CommonStatusCodes.SERVICE_VERSION_UPDATE_REQUIRED ->
                    "Google Play Services needs to be updated to connect your Google Account."
                CommonStatusCodes.CANCELED ->
                    "Google Account connection was canceled."
                12500 ->
                    "Google sign-in failed (code 12500). Check OAuth consent screen test users and signing SHA-1, or use Fixed Sheet & Web App mode."
                12501 ->
                    "Google Account selection was canceled."
                else ->
                    "Google sign-in failed (code ${error.statusCode}: ${CommonStatusCodes.getStatusCodeString(error.statusCode)}). You can also use Fixed Sheet & Web App mode."
            }
        }
        return error.localizedMessage?.takeIf { it.isNotBlank() }
            ?: "Google Account connection failed. Try again or use Fixed Sheet & Web App mode."
    }

    suspend fun authorize(activity: Activity): AuthorizationResult {
        val request = AuthorizationRequest.builder()
            .setRequestedScopes(requestedScopes)
            .build()
        return Identity.getAuthorizationClient(activity).authorize(request).awaitTask()
    }

    fun parseAuthorizationIntent(context: Context, data: Intent?): AuthorizationResult? {
        if (data == null) return null
        return Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(data)
    }

    suspend fun invalidateToken(context: Context, tokenToClear: String? = cachedAccessToken) {
        clearInMemoryToken()
        val token = tokenToClear?.takeIf { it.isNotBlank() } ?: return
        runCatching {
            val clearReq = ClearTokenRequest.builder().setToken(token).build()
            Identity.getAuthorizationClient(context).clearToken(clearReq).awaitTask()
        }
    }

    tailrec fun Context?.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

    private val SPREADSHEET_ID_REGEX = Regex("^[a-zA-Z0-9_-]{20,80}$")
    private val SPREADSHEET_URL_REGEX = Regex(
        """^https://docs\.google\.com/spreadsheets/d/([a-zA-Z0-9_-]{20,80})(?:[/?#].*)?$"""
    )

    fun extractSpreadsheetId(rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (SPREADSHEET_ID_REGEX.matches(trimmed)) return trimmed
        val match = SPREADSHEET_URL_REGEX.find(trimmed)
        return match?.groupValues?.getOrNull(1)?.takeIf { SPREADSHEET_ID_REGEX.matches(it) }
    }

    fun buildSafeSpreadsheetUrl(spreadsheetId: String): String? {
        val clean = spreadsheetId.trim()
        return if (SPREADSHEET_ID_REGEX.matches(clean)) {
            "https://docs.google.com/spreadsheets/d/$clean/edit"
        } else {
            null
        }
    }

    private suspend fun <T> Task<T>.awaitTask(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { result ->
            if (cont.isActive) cont.resume(result)
        }
        addOnFailureListener { e ->
            if (cont.isActive) cont.resumeWithException(e)
        }
        addOnCanceledListener {
            if (cont.isActive) cont.cancel()
        }
    }
}
