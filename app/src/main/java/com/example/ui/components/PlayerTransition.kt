package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Shared GPU-driven interactive expansion controller coordinating:
 * - Upward finger-following drag from VelourDock or MiniPlayer
 * - Downward finger-following dismiss from PlayerOverlay header or upper artwork strip
 * - Velocity-aware spring settling on release with immediate gesture interruption
 *
 * Uses synchronous [MutableFloatState] writes during pointer movement so zero coroutines
 * are allocated per frame.
 */
@Stable
class PlayerExpansionState(
    initialOpen: Boolean,
    private val scope: CoroutineScope,
) {
    val progress = Animatable(if (initialOpen) 1f else 0f)
    var rawProgress by mutableFloatStateOf(if (initialOpen) 1f else 0f)
        private set
    var isInteractive by mutableStateOf(false)
        private set

    private var settleJob: Job? = null

    val currentProgress: Float
        get() = (if (isInteractive) rawProgress else progress.value).coerceIn(0f, 1f)

    val isVisible: Boolean
        get() = isInteractive || progress.value > 0.002f

    fun beginDrag(startProgress: Float = currentProgress) {
        settleJob?.cancel()
        settleJob = null
        rawProgress = startProgress.coerceIn(0f, 1f)
        isInteractive = true
    }

    fun updateDragProgress(targetProgress: Float) {
        if (!isInteractive) isInteractive = true
        rawProgress = targetProgress.coerceIn(0f, 1f)
    }

    fun settleTo(
        open: Boolean,
        initialVelocityPerSec: Float = 0f,
        reduceMotion: Boolean = false,
        onSettled: (() -> Unit)? = null,
    ) {
        val release = currentProgress
        val target = if (open) 1f else 0f
        settleJob?.cancel()
        settleJob = scope.launch {
            progress.snapTo(release)
            isInteractive = false
            rawProgress = release
            if (reduceMotion) {
                progress.snapTo(target)
                rawProgress = target
            } else {
                progress.animateTo(
                    targetValue = target,
                    animationSpec = if (open) {
                        spring(dampingRatio = 0.86f, stiffness = 390f)
                    } else {
                        spring(dampingRatio = 0.90f, stiffness = 430f)
                    },
                    initialVelocity = initialVelocityPerSec.coerceIn(-6f, 6f),
                )
                rawProgress = target
            }
            onSettled?.invoke()
        }
    }

    fun syncProgrammatic(open: Boolean, reduceMotion: Boolean) {
        if (isInteractive) return
        val target = if (open) 1f else 0f
        if (kotlin.math.abs(progress.value - target) < 0.001f && settleJob?.isActive != true) return
        settleTo(open = open, initialVelocityPerSec = 0f, reduceMotion = reduceMotion)
    }

    fun cancelImmediate(open: Boolean) {
        settleJob?.cancel()
        isInteractive = false
        val target = if (open) 1f else 0f
        rawProgress = target
        scope.launch { progress.snapTo(target) }
    }
}

@Composable
fun rememberPlayerExpansionState(initialOpen: Boolean): PlayerExpansionState {
    val scope = rememberCoroutineScope()
    return remember(scope) { PlayerExpansionState(initialOpen = initialOpen, scope = scope) }
}
