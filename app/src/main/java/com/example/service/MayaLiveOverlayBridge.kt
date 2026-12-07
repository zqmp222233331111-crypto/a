package com.example.service

import com.example.model.AppLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class OverlayOrbState(
    val liveActive: Boolean = false,
    val isAppInForeground: Boolean = true,
    val isModelSpeaking: Boolean = false,
    val isMuted: Boolean = false,
    val isScreenShareOn: Boolean = false,
    val isSpeakerOn: Boolean = true,
    val assistantName: String = "Maya",
    val language: AppLanguage = AppLanguage.BANGLA
)

object MayaLiveOverlayBridge {
    private val _state = MutableStateFlow(OverlayOrbState())
    val state: StateFlow<OverlayOrbState> = _state.asStateFlow()

    @Volatile
    var onToggleMute: (() -> Unit)? = null

    @Volatile
    var onToggleScreenShare: (() -> Unit)? = null

    @Volatile
    var onToggleSpeakerPrivate: (() -> Unit)? = null

    @Volatile
    var onEndCall: (() -> Unit)? = null

    fun update(transform: (OverlayOrbState) -> OverlayOrbState) {
        _state.value = transform(_state.value)
    }

    fun reset() {
        _state.value = OverlayOrbState(isAppInForeground = _state.value.isAppInForeground)
    }
}
