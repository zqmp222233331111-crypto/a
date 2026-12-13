package com.example.firebase

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.util.concurrent.atomic.AtomicReference

object YouTubeOAuthHelper {
    private const val TAG = "YouTubeOAuth"

    val YOUTUBE_SCOPES = listOf(
        Scope("https://www.googleapis.com/auth/youtube.force-ssl"),
        Scope("https://www.googleapis.com/auth/yt-analytics.readonly")
    )

    private val cachedAccessToken = AtomicReference<String?>(null)

    fun currentAccessToken(): String? = cachedAccessToken.get()

    fun clearToken() {
        cachedAccessToken.set(null)
    }

    suspend fun authorizeOrGetToken(
        context: Context,
        resolutionLauncher: ActivityResultLauncher<IntentSenderRequest>? = null
    ): YouTubeAuthOutcome {
        val existing = cachedAccessToken.get()
        if (!existing.isNullOrBlank()) {
            return YouTubeAuthOutcome.Success(existing)
        }
        val activity = context.findActivity()
        return try {
            val client = if (activity != null) {
                Identity.getAuthorizationClient(activity)
            } else {
                Identity.getAuthorizationClient(context.applicationContext)
            }
            val request = AuthorizationRequest.builder()
                .setRequestedScopes(YOUTUBE_SCOPES)
                .build()
            val result: AuthorizationResult = client.authorize(request).await()
            if (result.hasResolution()) {
                val pi = result.pendingIntent
                if (pi != null && resolutionLauncher != null) {
                    resolutionLauncher.launch(IntentSenderRequest.Builder(pi.intentSender).build())
                    YouTubeAuthOutcome.ResolutionLaunched
                } else {
                    YouTubeAuthOutcome.NeedsUserConsent("YouTube Studio OAuth consent is required.")
                }
            } else {
                val token = result.accessToken
                if (!token.isNullOrBlank()) {
                    cachedAccessToken.set(token)
                    YouTubeAuthOutcome.Success(token)
                } else {
                    YouTubeAuthOutcome.Error("No YouTube OAuth access token returned.")
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "YouTube authorization check: ${e.message}")
            YouTubeAuthOutcome.Error(e.localizedMessage ?: "Could not authorize YouTube Studio access.")
        }
    }

    fun handleResolutionResult(context: Context, data: Intent?): YouTubeAuthOutcome {
        return try {
            val result = Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(data)
            val token = result.accessToken
            if (!token.isNullOrBlank()) {
                cachedAccessToken.set(token)
                YouTubeAuthOutcome.Success(token)
            } else {
                YouTubeAuthOutcome.Error("Authorization completed without access token.")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Resolution failed", e)
            YouTubeAuthOutcome.Error(e.localizedMessage ?: "YouTube permission was cancelled or failed.")
        }
    }
}

sealed interface YouTubeAuthOutcome {
    data class Success(val accessToken: String) : YouTubeAuthOutcome
    data object ResolutionLaunched : YouTubeAuthOutcome
    data class NeedsUserConsent(val message: String) : YouTubeAuthOutcome
    data class Error(val message: String) : YouTubeAuthOutcome
}
