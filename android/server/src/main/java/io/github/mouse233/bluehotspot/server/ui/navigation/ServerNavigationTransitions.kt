package io.github.mouse233.bluehotspot.server.ui.navigation

import androidx.compose.animation.ContentTransform
import androidx.compose.material3.HorizontalSharedAxisNavigationTransitions

/**
 * Shared navigation transitions for every destination in the server module, using the official
 * Material 3 navigation presets.
 *
 * Predictive back is deliberately not specified here: Material 3's gesture phase returns
 * `MutableContentTransform`, and NavDisplay 1.3.0-alpha06's predictive-pop spec still takes a
 * `ContentTransform`. NavDisplay's own default predictive-back transform handles the gesture, and
 * its `DeferredAnimatedContent` handoff carries that progress into cancel and commit animations
 * (b/430807423).
 */
internal object ServerNavigationTransitions {

    fun forward(): ContentTransform =
        HorizontalSharedAxisNavigationTransitions.forwardTransform()

    fun backward(): ContentTransform =
        HorizontalSharedAxisNavigationTransitions.backwardTransform()
}
