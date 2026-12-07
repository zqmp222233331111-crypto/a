package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AssistantPersona
import com.example.ui.i18n.LocalMayaStrings
import com.example.ui.i18n.MayaStrings
import com.example.ui.theme.LocalMayaColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun MayaAtmosphericBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val mayaColors = LocalMayaColors.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        mayaColors.backgroundTop,
                        mayaColors.backgroundBottom
                    )
                )
            )
    ) {
        content()
    }
}

@Composable
fun FrostedCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    containerColor: Color = LocalMayaColors.current.cardSurface,
    borderColor: Color = LocalMayaColors.current.cardBorder,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    Surface(
        modifier = modifier
            .shadow(
                elevation = 8.dp,
                shape = shape,
                ambientColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                spotColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
            )
            .then(
                if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
            ),
        shape = shape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(content = content)
    }
}

@Composable
fun MayaTopBar(
    title: String,
    isHome: Boolean,
    unreadNotifications: Int = 0,
    onMenuOrBackClick: () -> Unit,
    onNotificationClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val mayaColors = LocalMayaColors.current
    val strings = LocalMayaStrings.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = CircleShape,
            color = mayaColors.cardSurface,
            border = BorderStroke(1.dp, mayaColors.cardBorder),
            shadowElevation = 4.dp,
            modifier = Modifier
                .size(48.dp)
                .minimumInteractiveComponentSize()
                .testTag(if (isHome) "menu_button" else "back_button")
        ) {
            IconButton(onClick = onMenuOrBackClick) {
                Icon(
                    imageVector = if (isHome) Icons.Default.Menu else Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = if (isHome) strings.openMenuDesc else strings.backDesc,
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        Spacer(modifier = Modifier.width(14.dp))

        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        Surface(
            shape = CircleShape,
            color = mayaColors.cardSurface,
            border = BorderStroke(1.dp, mayaColors.cardBorder),
            shadowElevation = 4.dp,
            modifier = Modifier
                .size(48.dp)
                .minimumInteractiveComponentSize()
                .testTag("notifications_button")
        ) {
            IconButton(onClick = onNotificationClick) {
                BadgedBox(
                    badge = {
                        if (unreadNotifications > 0) {
                            Badge(
                                containerColor = MaterialTheme.colorScheme.tertiary,
                                contentColor = Color.White
                            ) {
                                Text(unreadNotifications.coerceAtMost(9).toString())
                            }
                        }
                    }
                ) {
                    Icon(
                        imageVector = if (unreadNotifications > 0) Icons.Filled.Notifications else Icons.Outlined.Notifications,
                        contentDescription = strings.openNotificationsDesc,
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
fun FirebaseAiNoticeBanner(
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val mayaColors = LocalMayaColors.current
    val strings = LocalMayaStrings.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = mayaColors.successContainer,
        border = BorderStroke(1.dp, mayaColors.successAccent.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = if (compact) 8.dp else 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = null,
                tint = mayaColors.successAccent,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = strings.homeBannerReady,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun NeuralConstellationOrb(
    persona: AssistantPersona,
    isListening: Boolean,
    isSpeaking: Boolean,
    batterySaver: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val mayaColors = LocalMayaColors.current
    val haloColor = when {
        isListening -> mayaColors.romanticAccent
        isSpeaking -> mayaColors.accentGlow
        persona == AssistantPersona.VENOM -> mayaColors.venomAccent
        persona == AssistantPersona.FRIDAY -> mayaColors.fridayAccent
        persona == AssistantPersona.JARVIS -> mayaColors.jarvisAccent
        else -> mayaColors.romanticAccent
    }
    val coreHighlight = when (persona) {
        AssistantPersona.VENOM -> Color(0xFFB794F4)
        AssistantPersona.FRIDAY -> Color(0xFF818CF8)
        AssistantPersona.JARVIS -> Color(0xFF4FD1C5)
        AssistantPersona.MAYA -> Color(0xFFF6AD55)
    }

    val transition = rememberInfiniteTransition(label = "orb_anim")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (batterySaver) 28000 else 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orb_rotation"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.94f,
        targetValue = if (isListening || isSpeaking) 1.08f else 1.02f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isListening || isSpeaking) 700 else 2200),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_pulse"
    )

    Box(
        modifier = modifier
            .size(216.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag("neural_orb_button"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val center = Offset(cx, cy)
            val baseRadius = (size.minDimension / 2f) * 0.56f * pulse

            // Soft radial atmosphere halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        haloColor.copy(alpha = if (isListening || isSpeaking) 0.42f else 0.24f),
                        haloColor.copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = size.minDimension / 2f
                ),
                radius = size.minDimension / 2f,
                center = center
            )

            // Outer tick ring
            val tickCount = if (batterySaver) 36 else 72
            val innerTickR = baseRadius * 1.18f
            val outerTickR = baseRadius * 1.32f
            for (i in 0 until tickCount) {
                val theta = ((i.toFloat() / tickCount) * 2f * PI + (angle * PI / 180f) * 0.25f)
                val activeBoost = if (isListening || isSpeaking) ((i + (angle / 10).toInt()) % 5 == 0) else false
                val start = Offset(
                    cx + (innerTickR * cos(theta)).toFloat(),
                    cy + (innerTickR * sin(theta)).toFloat()
                )
                val end = Offset(
                    cx + ((if (activeBoost) outerTickR * 1.1f else outerTickR) * cos(theta)).toFloat(),
                    cy + ((if (activeBoost) outerTickR * 1.1f else outerTickR) * sin(theta)).toFloat()
                )
                drawLine(
                    color = haloColor.copy(alpha = if (activeBoost) 0.75f else 0.34f),
                    start = start,
                    end = end,
                    strokeWidth = if (activeBoost) 2.5f else 1.4f
                )
            }

            // Deep dark cosmic core sphere
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF1A1412), Color(0xFF07080D)),
                    center = center,
                    radius = baseRadius
                ),
                radius = baseRadius,
                center = center
            )

            // Rim ring
            drawCircle(
                color = haloColor.copy(alpha = 0.65f),
                radius = baseRadius,
                center = center,
                style = Stroke(width = 3.5f)
            )

            // Neural constellation nodes inside core
            val nodeCount = if (batterySaver) 10 else 18
            val points = List(nodeCount) { idx ->
                val a = (idx * 137.5f + angle) * (PI / 180f)
                val r = baseRadius * (0.2f + ((idx * 31) % 65) / 100f)
                Offset(cx + (r * cos(a)).toFloat(), cy + (r * sin(a)).toFloat())
            }
            for (i in points.indices) {
                val p1 = points[i]
                val p2 = points[(i + 3) % points.size]
                val p3 = points[(i + 5) % points.size]
                drawLine(coreHighlight.copy(alpha = 0.35f), p1, p2, strokeWidth = 1.2f)
                drawLine(coreHighlight.copy(alpha = 0.2f), p1, p3, strokeWidth = 1.0f)
                drawCircle(coreHighlight.copy(alpha = 0.9f), radius = 2.6f, center = p1)
            }
        }
    }
}

enum class BottomNavTab(
    val route: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    HOME("home", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    SCAN("scan", Icons.Filled.QrCodeScanner, Icons.Outlined.QrCodeScanner, "nav_scan"),
    VOICE_STUDIO("voice_studio", Icons.Filled.GraphicEq, Icons.Outlined.GraphicEq, "nav_voice_studio"),
    YAADEIN("yaadein", Icons.Filled.Psychology, Icons.Outlined.Psychology, "nav_yaadein"),
    CHAT("chat", Icons.Filled.ChatBubble, Icons.Outlined.ChatBubbleOutline, "nav_chat");

    fun localizedLabel(strings: MayaStrings): String = when (this) {
        HOME -> strings.navHome
        SCAN -> strings.navScan
        VOICE_STUDIO -> strings.navVoiceStudio
        YAADEIN -> strings.navMemories
        CHAT -> strings.navChat
    }
}

@Composable
fun MayaBottomBar(
    currentRoute: String?,
    isListening: Boolean,
    assistantName: String = "Maya",
    onNavigateTab: (BottomNavTab) -> Unit,
    onVoiceOrbClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val mayaColors = LocalMayaColors.current
    val strings = LocalMayaStrings.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp),
            shape = RoundedCornerShape(30.dp),
            color = mayaColors.cardSurface.copy(alpha = 0.96f),
            border = BorderStroke(1.dp, mayaColors.cardBorder),
            shadowElevation = 12.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BottomNavItem(
                    tab = BottomNavTab.HOME,
                    strings = strings,
                    selected = currentRoute == BottomNavTab.HOME.route,
                    onClick = { onNavigateTab(BottomNavTab.HOME) },
                    modifier = Modifier.weight(1f)
                )
                BottomNavItem(
                    tab = BottomNavTab.SCAN,
                    strings = strings,
                    selected = currentRoute == BottomNavTab.SCAN.route,
                    onClick = { onNavigateTab(BottomNavTab.SCAN) },
                    modifier = Modifier.weight(1f)
                )
                BottomNavItem(
                    tab = BottomNavTab.VOICE_STUDIO,
                    strings = strings,
                    selected = currentRoute == BottomNavTab.VOICE_STUDIO.route,
                    onClick = { onNavigateTab(BottomNavTab.VOICE_STUDIO) },
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.weight(1.22f))
                BottomNavItem(
                    tab = BottomNavTab.YAADEIN,
                    strings = strings,
                    selected = currentRoute == BottomNavTab.YAADEIN.route,
                    onClick = { onNavigateTab(BottomNavTab.YAADEIN) },
                    modifier = Modifier.weight(1f)
                )
                BottomNavItem(
                    tab = BottomNavTab.CHAT,
                    strings = strings,
                    selected = currentRoute == BottomNavTab.CHAT.route,
                    onClick = { onNavigateTab(BottomNavTab.CHAT) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Unclipped overlay aligned with the exact orb slot so all 5 tabs + center orb fit cleanly
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Spacer(modifier = Modifier.weight(3f))
            Box(
                modifier = Modifier.weight(1.22f),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .offset(y = (-14).dp)
                        .size(58.dp)
                        .shadow(14.dp, CircleShape, ambientColor = MaterialTheme.colorScheme.primary)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                colors = if (isListening) {
                                    listOf(mayaColors.romanticAccent, MaterialTheme.colorScheme.primary)
                                } else {
                                    listOf(mayaColors.accentGlow, MaterialTheme.colorScheme.primary)
                                }
                            )
                        )
                        .border(3.dp, mayaColors.cardSurface, CircleShape)
                        .clickable(onClick = onVoiceOrbClick)
                        .testTag("voice_mic_fab"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isListening) Icons.Filled.Stop else Icons.Filled.Mic,
                        contentDescription = if (isListening) strings.liveEnd else strings.navVoiceSpeakWith(assistantName),
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.weight(2f))
        }
    }
}

@Composable
private fun BottomNavItem(
    tab: BottomNavTab,
    strings: MayaStrings,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeColor = MaterialTheme.colorScheme.primary
    val inactiveColor = MaterialTheme.colorScheme.onSurfaceVariant
    val tabLabel = tab.localizedLabel(strings)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                else Color.Transparent
            )
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize()
            .padding(horizontal = 2.dp, vertical = 6.dp)
            .testTag(tab.tag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
            contentDescription = tabLabel,
            tint = if (selected) activeColor else inactiveColor,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = tabLabel,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) activeColor else inactiveColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}
