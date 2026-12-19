package com.example.tvkeyboard

import android.view.KeyEvent as AKey
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/** tvOS-style keyboard: state holder (KbState) + composables. Geometry constants drive both layout and the focus pill. */

// ───────────── Look: flat translucent colours only ─────────────
private val PanelColor = Color(0xE61C1C1E)
private val KeyFill = Color(0x1AFFFFFF)  // white over the white pill stays white → pill can sit UNDER the keys
private val SelFill = Color(0x3DFFFFFF)  // abc/123 · Return · active side
private val KeyShape = RoundedCornerShape(12.dp)
private val PanelShape = RoundedCornerShape(26.dp)
private val TextPad = Modifier.padding(horizontal = 6.dp)
private val KeyGap = Arrangement.spacedBy(GAP.dp)
private val Glide: TweenSpec<Float> = tween(DUR, easing = FastOutSlowInEasing)
private val Bounce: TweenSpec<Float> = tween(120, easing = FastOutSlowInEasing)

// ───────────── Geometry (dp) ─────────────
// Rows: 0 suggestions (≤5) · 1 "qwertyuiop" · 2 "asdfghjkl" (half-key indent) · 3 [123|abc] "zxcvbnm" [Return] · 4 actions (5 keys):
//       Delete · Clear (left) · Space (middle) · Left · Right (right).
// Cursor id = row*10 + col. The [123|abc] key swaps rows 1-3 between QWERTY and numbers/symbols.
private const val COLS = 10
private const val CELL_W = 56f
private const val CELL_H = 48f
private const val GAP = 5f
private const val SECTION = 8f
private const val PAD = 14f
private const val MARGIN = 24f
private const val LIFT = 3f
private const val SUG_H = 36f
private const val ACT_H = 44f
private const val DUR = 150
private const val STEP = CELL_W + GAP
private const val CW = COLS * CELL_W + (COLS - 1) * GAP
private const val SW = (CW - 4 * GAP) / 5
private const val SIDE_W = (CW - 7 * CELL_W - 8 * GAP) / 2
private const val Y_KEYS = SUG_H + SECTION
private const val Y_ACT = Y_KEYS + 3 * CELL_H + 2 * GAP + SECTION
private const val MODE = 30 // the "123" / "abc" toggle (row 3, col 0)
private const val RET = 38  // Return (row 3, col 8) — sits where Delete used to be
private const val DEL = 40  // Delete (row 4, col 0) — the only key that auto-repeats
// Delete · Clear · Space · Left · Right (widths sum to CW - 4*GAP; mirrored so Space is dead centre)
private val ACT_W = floatArrayOf(90f, 90f, 225f, 90f, 90f)
private val ACT_X = FloatArray(5).also { var x = 0f; for (i in 0 until 5) { it[i] = x; x += ACT_W[i] + GAP } }

private fun kw(r: Int, c: Int) = when (r) {
    0 -> SW
    3 -> if (c == 0 || c == 8) SIDE_W else CELL_W
    4 -> ACT_W[c]
    else -> CELL_W
}
private fun kh(r: Int) = when (r) { 0 -> SUG_H; 4 -> ACT_H; else -> CELL_H }
private fun kx(r: Int, c: Int) = when (r) {
    0 -> c * (SW + GAP)
    2 -> STEP / 2 + c * STEP
    3 -> if (c == 0) 0f else SIDE_W + GAP + (c - 1) * STEP
    4 -> ACT_X[c]
    else -> c * STEP
}
private fun ky(r: Int) = when (r) { 0 -> 0f; 4 -> Y_ACT; else -> Y_KEYS + (r - 1) * (CELL_H + GAP) }

private const val ABC = "qwertyuiopasdfghjklzxcvbnm"
private const val SYM = "1234567890@#&()-/:;.,?!'\"_"
private val AbcLabels = Array(26) { ABC[it].toString() }
private val SymLabels = Array(26) { SYM[it].toString() }
private fun labelIdx(r: Int, c: Int) = when (r) { 1 -> c; 2 -> 10 + c; else -> 18 + c } // row 3: c = 1..7 → 19..25

// ───────────── State holder: all input logic, one long-lived key handler ─────────────
@Stable
class KbState(private val keywords: Keywords) {
    var cursor by mutableIntStateOf(10); private set   // starts on "a"
    var pressed by mutableStateOf(false); private set
    var symbols by mutableStateOf(false)                 // false = QWERTY, true = numbers & symbols
    var onRight by mutableStateOf(true)                  // keyboard anchored right (default)
    var onSubmit: (String) -> Unit = {}                  // Return key; set by AppleTvKeyboard
    private var raw by mutableStateOf("")
    private var returnId = 10                            // focus memory: key we left to enter the suggestion bar

    var text: String
        get() = raw
        set(v) {
            raw = v
            if (cursor < 10 && cursor % 10 >= suggestions.size) cursor = returnId // suggestion row emptied
        }

    private val word: String get() = raw.substringAfterLast(' ')
    val suggestions: List<String> by derivedStateOf { keywords.suggest(word) }
    val onKey: (KeyEvent) -> Boolean = { handle(it) }

    private fun cols(r: Int) = when (r) { 0 -> suggestions.size; 1 -> 10; 4 -> 5; else -> 9 }
    private fun go(id: Int): Boolean { cursor = id; return true }

    private fun handle(e: KeyEvent): Boolean {
        val k = e.nativeKeyEvent
        val down = e.type == KeyEventType.KeyDown
        val first = down && k.repeatCount == 0
        return when (k.keyCode) {
            AKey.KEYCODE_DPAD_CENTER, AKey.KEYCODE_ENTER, AKey.KEYCODE_NUMPAD_ENTER -> {
                pressed = down
                if (first || (down && cursor == DEL)) activate() // only Delete auto-repeats
                true
            }
            AKey.KEYCODE_DPAD_LEFT, AKey.KEYCODE_DPAD_RIGHT, AKey.KEYCODE_DPAD_UP, AKey.KEYCODE_DPAD_DOWN ->
                down && move(k.keyCode) // false at an edge → system focus search leaves the keyboard (no traps)
            AKey.KEYCODE_MENU, AKey.KEYCODE_MEDIA_PLAY_PAUSE, AKey.KEYCODE_PROG_YELLOW -> {
                if (first) onRight = !onRight
                true
            }
            else -> false
        }
    }

    private fun move(code: Int): Boolean {
        val r = cursor / 10
        val c = cursor % 10
        return when (code) {
            AKey.KEYCODE_DPAD_LEFT -> c > 0 && go(cursor - 1)
            AKey.KEYCODE_DPAD_RIGHT -> c < cols(r) - 1 && go(cursor + 1)
            AKey.KEYCODE_DPAD_UP -> vertical(r, c, -1)
            else -> vertical(r, c, 1)
        }
    }

    private fun vertical(r: Int, c: Int, d: Int): Boolean {
        val t = r + d
        if (t < 0 || t > 4 || cols(t) == 0) return false
        if (r == 0) return go(returnId)       // leaving suggestions: back to the exact key we came from
        if (t == 0) returnId = cursor
        val cx = kx(r, c) + kw(r, c) / 2      // otherwise: nearest item by horizontal centre
        var best = 0
        var bd = Float.MAX_VALUE
        for (i in 0 until cols(t)) {
            val dx = abs(kx(t, i) + kw(t, i) / 2 - cx)
            if (dx < bd) { bd = dx; best = i }
        }
        return go(t * 10 + best)
    }

    private fun activate() {
        val r = cursor / 10
        val c = cursor % 10
        when {
            r == 0 -> suggestions.getOrNull(c)?.let { text = raw.dropLast(word.length) + it + " " }
            r == 4 -> when (c) {
                0 -> text = raw.dropLast(1)                                         // Delete
                1 -> text = ""                                                      // Clear
                2 -> if (raw.isNotEmpty() && !raw.endsWith(' ')) text = raw + " "   // Space
                3 -> onRight = false                                                // ← Left
                else -> onRight = true                                              // Right →
            }
            r == 3 && c == 0 -> symbols = !symbols
            r == 3 && c == 8 -> onSubmit(raw.trim())                                // Return
            else -> text = raw + (if (symbols) SymLabels else AbcLabels)[labelIdx(r, c)]
        }
    }
}

@Composable
fun rememberKbState(keywords: Keywords = DefaultKeywords) = remember(keywords) { KbState(keywords) }

// ───────────── UI ─────────────
@Composable
fun AppleTvKeyboard(
    state: KbState,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val focus = remember { FocusRequester() }
    var rootW by remember { mutableIntStateOf(0) }
    val slide by animateFloatAsState(if (state.onRight) 0f else 1f, Glide, label = "side")
    SideEffect { state.onSubmit = onSubmit }
    LaunchedEffect(Unit) { focus.requestFocus() }
    BackHandler(onBack = onDismiss)

    Box(modifier.fillMaxSize().onSizeChanged { rootW = it.width }) {
        Box(
            Modifier
                .align(Alignment.BottomEnd)
                .padding(MARGIN.dp)
                // Left/Right slide: GPU translation only, read in the layer phase (no recomposition per frame)
                .graphicsLayer { translationX = -slide * (rootW - size.width - 2 * MARGIN * density) }
                .background(PanelColor, PanelShape)
                .onKeyEvent(state.onKey)
                .focusRequester(focus)
                .focusable()
                .padding(PAD.dp),
        ) {
            FocusPill(state)
            Column {
                Row(Modifier.height(SUG_H.dp), horizontalArrangement = KeyGap) {
                    val s = state.suggestions
                    for (i in s.indices) KeyCell(state, i, s[i], SW, SUG_H, T2, T2f)
                }
                Spacer(Modifier.height(SECTION.dp))
                Column(verticalArrangement = KeyGap) {
                    val sym = state.symbols
                    val labels = if (sym) SymLabels else AbcLabels
                    Row(horizontalArrangement = KeyGap) {
                        for (c in 0 until 10) KeyCell(state, 10 + c, labels[c], CELL_W, CELL_H, T1, T1f)
                    }
                    Row(Modifier.padding(start = (STEP / 2).dp), horizontalArrangement = KeyGap) {
                        for (c in 0 until 9) KeyCell(state, 20 + c, labels[10 + c], CELL_W, CELL_H, T1, T1f)
                    }
                    Row(horizontalArrangement = KeyGap) {
                        KeyCell(state, MODE, if (sym) "abc" else "123", SIDE_W, CELL_H, T3, T3f, SelFill)
                        for (c in 1..7) KeyCell(state, 30 + c, labels[18 + c], CELL_W, CELL_H, T1, T1f)
                        KeyCell(state, RET, "Return", SIDE_W, CELL_H, T3, T3f, SelFill)
                    }
                }
                Spacer(Modifier.height(SECTION.dp))
                Row(horizontalArrangement = KeyGap) {
                    KeyCell(state, DEL, "Delete", ACT_W[0], ACT_H, T3, T3f)
                    KeyCell(state, 41, "Clear", ACT_W[1], ACT_H, T3, T3f)
                    KeyCell(state, 42, "Space", ACT_W[2], ACT_H, T3, T3f)
                    KeyCell(state, 43, "← Left", ACT_W[3], ACT_H, T3, T3f, if (state.onRight) KeyFill else SelFill)
                    KeyCell(state, 44, "Right →", ACT_W[4], ACT_H, T3, T3f, if (state.onRight) SelFill else KeyFill)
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
    off: TextStyle, on: TextStyle, fill: Color = KeyFill,
) {
    val focused by remember(st, id) { derivedStateOf { st.cursor == id } }
    Box(Modifier.size(w.dp, h.dp).background(fill, KeyShape), contentAlignment = Alignment.Center) {
        BasicText(label, modifier = TextPad, style = if (focused) on else off, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
