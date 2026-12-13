package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.MayaGlowCard
import com.example.ui.i18n.LocalMayaStrings
import com.example.ui.theme.MayaCyan
import com.example.ui.theme.MayaRose
import com.example.ui.theme.MayaViolet

@Composable
fun AboutMayaScreen(onBack: () -> Unit) {
    BackHandler { onBack() }
    val strings = LocalMayaStrings.current

    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenHeader(strings.aboutTitle, onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                MayaGlowCard(accentColor = MayaRose) {
                    Text("Maya AI Companion", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Bilingual companion featuring 8 cute calibrated feminine voices, ultra-low-latency Live Voice/Video calls, live web & weather lookup, multi-step screen control, and a one-command storage cache cleaner.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}

@Composable
fun SetupGuideScreen(
    onOpenPhoneHub: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val strings = LocalMayaStrings.current

    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenHeader(strings.setupGuideTitle, onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                MayaGlowCard(accentColor = MayaViolet) {
                    Text("1. Accessibility Service (One-Command Cache Cleaner & Screen Agent)", fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text("Open Phone Control -> Settings -> Accessibility -> Maya Accessibility Service to let Maya inspect screens, tap, scroll, and automatically sweep app caches without ever touching Clear Data.")
                }
            }
            item {
                MayaGlowCard(accentColor = MayaCyan) {
                    Text("2. Microphone & Camera", fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text("Granted on demand when starting Live Voice Calls, Live Video Calls, or Vision Scans.")
                }
            }
            item {
                Button(onClick = onOpenPhoneHub, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                    Text(strings.phoneHubTitle)
                }
            }
        }
    }
}
