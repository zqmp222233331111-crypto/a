package com.example.service

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class OverlayOrbState {
    HIDDEN,
    LISTENING,
    THINKING,
    SPEAKING
}

object MayaLiveOverlayBridge {
    private val _orbState = MutableStateFlow(OverlayOrbState.HIDDEN)
    val orbState: StateFlow<OverlayOrbState> = _orbState.asStateFlow()

    private val _statusText = MutableStateFlow("")
    val statusText: StateFlow<String> = _statusText.asStateFlow()

    fun update(state: OverlayOrbState, caption: String = "") {
        _orbState.value = state
        _statusText.value = caption
    }

    fun hide() {
        _orbState.value = OverlayOrbState.HIDDEN
        _statusText.value = ""
    }
}
