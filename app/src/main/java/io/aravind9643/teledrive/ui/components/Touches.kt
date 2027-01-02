package io.aravind9643.teledrive.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import io.aravind9643.core.ui.motion.pop
import io.aravind9643.core.ui.theme.LocalReduceMotion

/*
 * The small movements that answer a tap or show that something changed. They are springs, so a second tap turns them
 * round midway, and Android's own "Remove animations" setting switches them all off. Reduce motion stills the rest.
 */

/** Springs up to size when it first appears. */
@Composable
fun Modifier.arrive(): Modifier {
    val scale = remember { Animatable(0.7f) }
    val still = LocalReduceMotion.current
    LaunchedEffect(Unit) { if (still) scale.snapTo(1f) else scale.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow)) }
    return graphicsLayer { scaleX = scale.value; scaleY = scale.value }
}

/** Gives a little under the finger and springs back. */
fun Modifier.squeeze(touch: InteractionSource): Modifier = composed {
    val pressed by touch.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed && !LocalReduceMotion.current) 0.94f else 1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), label = "squeeze")
    graphicsLayer { scaleX = scale; scaleY = scale }
}

/** Runs from nothing up to [to] the first time it is shown, for bars that compare sizes. */
@Composable
fun grow(to: Float): () -> Float {
    var goal by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(to) { goal = to }
    val shown = animateFloatAsState(goal, spring(stiffness = Spring.StiffnessLow), label = "grow")
    return { shown.value }
}

/** A number that rolls up as it grows and down as it shrinks. */
@Composable
fun Count(value: Int, modifier: Modifier = Modifier, style: TextStyle = LocalTextStyle.current) = AnimatedContent(
    value, modifier, label = "count",
    transitionSpec = {
        val way = if (targetState > initialState) 1 else -1
        ((fadeIn() + slideInVertically { way * it / 2 }) togetherWith (fadeOut() + slideOutVertically { -way * it / 2 })).using(SizeTransform(clip = false))
    },
) { Text("$it", style = style) }

/** A mark that pops in beside a name and out again. */
@Composable
fun Mark(shown: Boolean, content: @Composable () -> Unit) =
    AnimatedVisibility(shown, enter = fadeIn() + scaleIn(spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), 0.3f), exit = fadeOut() + scaleOut(targetScale = 0.3f)) { content() }

/** The tick at the end of a row while picking. */
@Composable
fun Tick(on: Boolean, modifier: Modifier = Modifier) {
    val colour by animateColorAsState(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, label = "tick")
    Icon(Icons.Rounded.CheckCircle, null, modifier.pop(on), colour)
}

/** [instead] takes the place of [content], as when a row's menu turns into its tick. */
@Composable
fun Turn(other: Boolean, instead: @Composable () -> Unit, content: @Composable () -> Unit) = AnimatedContent(
    other, label = "turn", transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.6f)) togetherWith (fadeOut() + scaleOut(targetScale = 0.6f)) },
) { if (it) instead() else content() }
