package com.example.ui.components

import android.annotation.SuppressLint
import android.net.Uri
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.data.avatar.AvatarStudioBridge
import com.example.data.avatar.AvatarStudioRepository
import com.example.data.avatar.AvatarStudioUiState
import org.json.JSONObject
import java.io.ByteArrayInputStream

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun AvatarStageView(
    avatarState: AvatarStudioUiState,
    speechAmplitude: Float,
    modifier: Modifier = Modifier,
    showOverlayLabels: Boolean = true
) {
    val context = LocalContext.current
    val repo = remember(context) { AvatarStudioRepository(context) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var pageLoaded by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.stopLoading()
            webViewRef?.destroy()
            webViewRef = null
        }
    }

    // Push updates cleanly to WebGL stage whenever Compose state changes
    LaunchedEffect(
        pageLoaded,
        avatarState.backdrop,
        avatarState.cameraPreset,
        avatarState.activeOutfit,
        avatarState.dressingStage.stepIndex,
        avatarState.activeAction,
        avatarState.actionTriggerSeq
    ) {
        val wv = webViewRef ?: return@LaunchedEffect
        if (!pageLoaded) return@LaunchedEffect
        val outfit = avatarState.activeOutfit
        val jsBackdrop = JSONObject.quote(avatarState.backdrop.hexColor)
        val jsPreset = JSONObject.quote(avatarState.cameraPreset.id)
        val jsCat = JSONObject.quote(outfit.category.id)
        val jsAccent = JSONObject.quote(outfit.accentHex)
        val jsSec = JSONObject.quote(outfit.secondaryHex)
        val jsName = JSONObject.quote(outfit.name)
        val jsAction = JSONObject.quote(avatarState.activeAction.id)
        val jsPose = JSONObject.quote(avatarState.customPoseJson)

        wv.evaluateJavascript(
            """
            if (window.MayaStudio) {
              window.MayaStudio.setBackdrop($jsBackdrop);
              window.MayaStudio.setCameraPreset($jsPreset);
              window.MayaStudio.setOutfitStyle($jsCat, $jsAccent, $jsSec, $jsName);
              window.MayaStudio.setDressingStage(${avatarState.dressingStage.stepIndex});
              window.MayaStudio.setAction($jsAction, $jsPose);
            }
            """.trimIndent(),
            null
        )
    }

    // Load or swap real .glb/.vrm file URL whenever outfit modelUrl changes
    val effectiveModelUrl = avatarState.activeOutfit.effectiveModelLoadUrl()
    LaunchedEffect(pageLoaded, effectiveModelUrl) {
        val wv = webViewRef ?: return@LaunchedEffect
        if (!pageLoaded) return@LaunchedEffect
        val jsUrl = JSONObject.quote(effectiveModelUrl)
        wv.evaluateJavascript(
            "if (window.MayaStudio) { window.MayaStudio.loadModelUrl($jsUrl); }",
            null
        )
    }

    // Stream real-time voice amplitude at frame cadence for Lip-Sync
    LaunchedEffect(pageLoaded, speechAmplitude) {
        val wv = webViewRef ?: return@LaunchedEffect
        if (!pageLoaded) return@LaunchedEffect
        wv.evaluateJavascript(
            "if (window.MayaStudio) { window.MayaStudio.setMouthAmplitude($speechAmplitude); }",
            null
        )
    }

    val backdropColor = remember(avatarState.backdrop.hexColor) {
        runCatching { Color(android.graphics.Color.parseColor(avatarState.backdrop.hexColor)) }
            .getOrElse { Color(0xFF121324) }
    }

    Box(
        modifier = modifier
            .background(backdropColor)
            .testTag("avatar_3d_stage_container")
    ) {
        if (avatarState.isShowcasePortraitMode) {
            RealisticShowcasePortraitStage(
                avatarState = avatarState,
                speechAmplitude = speechAmplitude,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.mediaPlaybackRequiresUserGesture = false
                        settings.cacheMode = WebSettings.LOAD_DEFAULT
                        addJavascriptInterface(
                            object {
                                @JavascriptInterface
                                fun onStageEvent(type: String, msg: String) {
                                    when (type) {
                                        "model_loaded" -> AvatarStudioBridge.setModelLoadStatus(null, msg)
                                        "model_error" -> AvatarStudioBridge.setModelLoadStatus(msg, "")
                                    }
                                }
                            },
                            "MayaAndroidBridge"
                        )
                        webViewClient = object : WebViewClient() {
                            override fun onPageFinished(view: WebView?, url: String?) {
                                pageLoaded = true
                            }

                            override fun shouldInterceptRequest(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): WebResourceResponse? {
                                val u: Uri = request?.url ?: return super.shouldInterceptRequest(view, request)
                                if (!u.host.equals("maya-studio.local", ignoreCase = true)) {
                                    return super.shouldInterceptRequest(view, request)
                                }
                                val path = u.path.orEmpty()
                                val corsHeaders = mapOf(
                                    "Access-Control-Allow-Origin" to "*",
                                    "Access-Control-Allow-Methods" to "GET, OPTIONS",
                                    "Cache-Control" to "no-cache"
                                )
                                if (path == "/avatar_stage.html" || path == "/") {
                                    return runCatching {
                                        WebResourceResponse(
                                            "text/html",
                                            "UTF-8",
                                            200,
                                            "OK",
                                            corsHeaders,
                                            ctx.assets.open("avatar_stage.html")
                                        )
                                    }.getOrNull()
                                }
                                val resolved = repo.resolveServeFile(path)
                                if (resolved != null) {
                                    return WebResourceResponse(
                                        resolved.second,
                                        null,
                                        200,
                                        "OK",
                                        corsHeaders,
                                        resolved.first
                                    )
                                }
                                return WebResourceResponse(
                                    "text/plain",
                                    "UTF-8",
                                    404,
                                    "Not Found",
                                    corsHeaders,
                                    ByteArrayInputStream(ByteArray(0))
                                )
                            }
                        }
                        loadUrl("https://maya-studio.local/avatar_stage.html")
                        webViewRef = this
                    }
                }
            )
        }

        // Top Outfit + Lip-Sync Indicator Pill
        if (showOverlayLabels) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xAA0E1020),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x33FFFFFF))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.Checkroom,
                            contentDescription = null,
                            tint = Color(0xFFF472B6),
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = avatarState.activeOutfit.name,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                }
                if (speechAmplitude > 0.05f) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xCC10B981)
                    ) {
                        Icon(
                            Icons.Filled.GraphicEq,
                            contentDescription = "Lip-sync active",
                            tint = Color.White,
                            modifier = Modifier
                                .padding(5.dp)
                                .size(14.dp)
                        )
                    }
                }
            }
        }

        // Modest 4-Stage Step-by-Step Dressing Room Curtain Overlay
        AnimatedVisibility(
            visible = avatarState.dressingStage.stepIndex in 1..4,
            enter = fadeIn(tween(260)),
            exit = fadeOut(tween(320)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            val stage = avatarState.dressingStage
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                shape = RoundedCornerShape(18.dp),
                color = Color(0xDD14162B),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x66F472B6))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stage.title,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFF9A8D4)
                        )
                        Text(
                            text = "${(stage.progress * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFA5B4FC)
                        )
                    }
                    LinearProgressIndicator(
                        progress = { stage.progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                    Text(
                        text = stage.detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun RealisticShowcasePortraitStage(
    avatarState: AvatarStudioUiState,
    speechAmplitude: Float,
    modifier: Modifier = Modifier
) {
    val drawableId = remember(avatarState.activeOutfit.drawableKey, avatarState.activeOutfit.category) {
        when (avatarState.activeOutfit.drawableKey) {
            "img_maya_look_street" -> R.drawable.img_maya_look_street
            "img_maya_look_evening" -> R.drawable.img_maya_look_evening
            "img_maya_look_fusion" -> R.drawable.img_maya_look_fusion
            "img_maya_look_casual" -> R.drawable.img_maya_look_casual
            else -> when (avatarState.activeOutfit.category) {
                com.example.model.WardrobeCategory.WESTERN -> R.drawable.img_maya_look_street
                com.example.model.WardrobeCategory.EVENING -> R.drawable.img_maya_look_evening
                com.example.model.WardrobeCategory.SAREE,
                com.example.model.WardrobeCategory.KURTI,
                com.example.model.WardrobeCategory.LEHENGA -> R.drawable.img_maya_look_fusion
                else -> R.drawable.img_maya_look_casual
            }
        }
    }

    val infinite = rememberInfiniteTransition(label = "showcase_sway")
    val sway by infinite.animateFloat(
        initialValue = -1.2f,
        targetValue = 1.2f,
        animationSpec = infiniteRepeatable(tween(2600), RepeatMode.Reverse),
        label = "sway"
    )
    val scalePulse = 1.0f + (speechAmplitude * 0.03f)
    val isVeiled = avatarState.dressingStage.stepIndex in 1..3

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Image(
            painter = painterResource(id = drawableId),
            contentDescription = avatarState.activeOutfit.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    rotationZ = sway * 0.45f
                    scaleX = scalePulse
                    scaleY = scalePulse
                }
        )
        // Subtle voice-reactive studio rim aura
        if (speechAmplitude > 0.05f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(
                        width = (2 + speechAmplitude * 4).dp,
                        brush = Brush.verticalGradient(
                            listOf(Color(0x8838BDF8), Color(0x88F472B6))
                        ),
                        shape = RoundedCornerShape(0.dp)
                    )
            )
        }
        // Stylish Dressing Veil Effect in Showcase Mode while dressing steps 1..3 run
        if (isVeiled) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(0.72f)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xCC1E1B4B), Color(0xEE831843))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "ড্রেসিং রুমে পোশাক প্রস্তুত হচ্ছে...",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(24.dp)
                )
            }
        }
    }
}
