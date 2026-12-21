package com.example.tvkeyboard

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** tvOS-style keyboard UI. State and key handling live in [KbState]; geometry lives in KeyboardLayout.kt. */

// ───────────── Look: flat translucent colours only ─────────────
private val PanelColor = Color(0xE61C1C1E)
private val KeyFill = Color(0x1AFFFFFF)  // white over the white pill stays white → pill can sit UNDER the keys
private val SelFill = Color(0x3DFFFFFF)  // function keys · Return · active Shift / Caps
private val KeyShape = RoundedCornerShape(12.dp)
private val PanelShape = RoundedCornerShape(26.dp)
private val TextPad = Modifier.padding(horizontal = 6.dp)
private val KeyGap = Arrangement.spacedBy(GAP.dp)
private val Glide: TweenSpec<Float> = tween(DUR, easing = FastOutSlowInEasing)
private val Bounce: TweenSpec<Float> = tween(120, easing = FastOutSlowInEasing)

/** The whole keyboard, centred at the bottom of the input-method window. */
@Composable
fun TvKeyboardPanel(state: KbState, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(bottom = MARGIN.dp), contentAlignment = Alignment.BottomCenter) {
        Box(Modifier.background(PanelColor, PanelShape).padding(PAD.dp)) {
            FocusPill(state)
            Column {
                Row(Modifier.height(SUG_H.dp), horizontalArrangement = KeyGap) {
                    val s = state.suggestions
                    for (i in s.indices) KeyCell(state, i, s[i], SW, SUG_H, T2, T2f)
                }
                Spacer(Modifier.height(SECTION.dp))
                Column(verticalArrangement = KeyGap) {
                    val page = state.page
                    val upper = state.upper
                    Row(horizontalArrangement = KeyGap) {
                        for (c in 0 until 10) KeyCell(state, 10 + c, keyLabel(page, upper, 1, c), CELL_W, CELL_H, T1, T1f)
                    }
                    Row(Modifier.padding(start = (STEP / 2).dp), horizontalArrangement = KeyGap) {
                        for (c in 0 until 9) KeyCell(state, 20 + c, keyLabel(page, upper, 2, c), CELL_W, CELL_H, T1, T1f)
                    }
                    Row(horizontalArrangement = KeyGap) {
                        val capsOn = page == Page.LETTERS && state.caps
                        KeyCell(state, KEY_CAPS, capsKeyLabel(page, capsOn), SIDE_W, CELL_H, T3, T3f, if (capsOn) SelFill else KeyFill)
                        for (c in 1..7) KeyCell(state, 30 + c, keyLabel(page, upper, 3, c), CELL_W, CELL_H, T1, T1f)
                        KeyCell(state, KEY_RETURN, state.returnLabel, SIDE_W, CELL_H, T3, T3f, SelFill)
                    }
                }
                Spacer(Modifier.height(SECTION.dp))
                Row(horizontalArrangement = KeyGap) {
                    val page = state.page
                    KeyCell(state, KEY_DELETE, "Delete", ACT_W[0], ACT_H, T3, T3f)
                    // Shift only means something on the letter page; it is dimmed on the symbol pages.
                    KeyCell(state, KEY_SHIFT, if (state.shift) "SHIFT" else "Shift", ACT_W[1], ACT_H, T3, T3f,
                        if (state.shift) SelFill else KeyFill, dim = page != Page.LETTERS)
                    KeyCell(state, KEY_MODE, modeKeyLabel(page), ACT_W[2], ACT_H, T3, T3f, SelFill)
                    KeyCell(state, KEY_SPACE, "Space", ACT_W[3], ACT_H, T3, T3f)
                    KeyCell(state, KEY_LEFT, "←", ACT_W[4], ACT_H, T3, T3f)
                    KeyCell(state, KEY_RIGHT, "→", ACT_W[5], ACT_H, T3, T3f)
                }
            }
        }
    }
}

/** White focus pill. Layout size = target size; the glide is a FLIP on translation/scale, so corners are exact at rest. */
@Composable
private fun FocusPill(st: KbState) {
    val r = st.cursor / 10
    val c = st.cursor % 10
    val tw = kw(r, c) + 2 * LIFT
    val th = kh(r) + 2 * LIFT
    val ax by animateFloatAsState(kx(r, c) - LIFT, Glide, label = "x")
    val ay by animateFloatAsState(ky(r) - LIFT, Glide, label = "y")
    val aw by animateFloatAsState(tw, Glide, label = "w")
    val ah by animateFloatAsState(th, Glide, label = "h")
    val p by animateFloatAsState(if (st.pressed) 0.9f else 1f, Bounce, label = "press")
    Box(
        Modifier
            .size(tw.dp, th.dp)
            .graphicsLayer {
                transformOrigin = TransformOrigin(0f, 0f)
                scaleX = aw / tw * p
                scaleY = ah / th * p
                translationX = (ax + aw * (1f - p) / 2f) * density
                translationY = (ay + ah * (1f - p) / 2f) * density
            }
            .background(Color.White, KeyShape),
    )
}

/** Only recomposes when its own focus flips (derivedStateOf), not on every cursor move. */
@Composable
private fun KeyCell(
    st: KbState, id: Int, label: String, w: Float, h: Float,
    off: TextStyle, on: TextStyle, fill: Color = KeyFill, dim: Boolean = false,
) {
    val focused by remember(st, id) { derivedStateOf { st.cursor == id } }
    Box(
        Modifier.size(w.dp, h.dp).alpha(if (dim) 0.35f else 1f).background(fill, KeyShape),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(label, modifier = TextPad, style = if (focused) on else off, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
