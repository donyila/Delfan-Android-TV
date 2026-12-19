package com.delfan.tv.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.focus.FocusRequester
import kotlinx.coroutines.delay

/**
 * Moves focus from the sidebar into the destination screen after a sidebar
 * item is selected. Only navigation started from the sidebar sets [pending].
 */
internal class SidebarFocusCoordinator {
    var pending by mutableStateOf(false)
        private set
    var targetRoute by mutableStateOf<String?>(null)
        private set
    var generation by mutableIntStateOf(0)
        private set

    fun onSidebarNavigate(route: String) {
        targetRoute = route
        generation += 1
        pending = true
    }

    fun complete(generation: Int) {
        if (this.generation == generation) pending = false
    }

    fun completeCurrent() {
        pending = false
    }
}

internal val LocalSidebarFocusCoordinator = staticCompositionLocalOf<SidebarFocusCoordinator?> { null }
internal val LocalScreenRoute = staticCompositionLocalOf<String?> { null }

@Composable
internal fun ScreenRouteScope(route: String, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalScreenRoute provides route, content = content)
}

/**
 * Requests focus on [requester] when the sidebar opened this route and the
 * target control is ready. Waits for composition/layout and retries briefly.
 */
@Composable
internal fun SidebarNavigationFocusTarget(
    ready: Boolean,
    requester: FocusRequester?,
) {
    val coordinator = LocalSidebarFocusCoordinator.current ?: return
    val route = LocalScreenRoute.current
    val pendingForRoute = coordinator.pending && coordinator.targetRoute == route
    val generation = coordinator.generation
    LaunchedEffect(pendingForRoute, generation, ready, requester) {
        if (!pendingForRoute || !ready || requester == null) return@LaunchedEffect
        // Wait until the destination control is composed and laid out.
        withFrameNanos { }
        withFrameNanos { }
        repeat(8) {
            if (!coordinator.pending || coordinator.generation != generation) return@LaunchedEffect
            val requested = runCatching { requester.requestFocus() }.isSuccess
            if (requested) {
                coordinator.complete(generation)
                return@LaunchedEffect
            }
            delay(40)
        }
    }
}
