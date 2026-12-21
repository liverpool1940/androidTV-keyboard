package com.example.tvkeyboard

/**
 * Geometry and key labels. Pure Kotlin (no Android, no Compose) so the layout maths can be tested on a plain JVM.
 *
 * Cursor id = row * 10 + column
 *   row 0  suggestions (0..5 of them)
 *   row 1  q w e r t y u i o p                        10 keys
 *   row 2  a s d f g h j k l                          9 keys, half-key indent
 *   row 3  [Caps] z x c v b n m [Return]              9 keys; [Caps] is "#+=" / "123" on the symbol pages
 *   row 4  [Delete] [Shift] [123] [Space] [<-] [->]   6 keys
 */
enum class Page { LETTERS, SYMBOLS, MORE_SYMBOLS }

// ───────────── Geometry (dp) ─────────────
internal const val COLS = 10
internal const val CELL_W = 56f
internal const val CELL_H = 48f
internal const val GAP = 5f
internal const val SECTION = 8f
internal const val PAD = 14f
internal const val MARGIN = 12f   // gap under the panel
internal const val LIFT = 3f
internal const val SUG_H = 36f
internal const val ACT_H = 44f
internal const val DUR = 150
internal const val STEP = CELL_W + GAP
internal const val CW = COLS * CELL_W + (COLS - 1) * GAP
internal const val SW = (CW - 4 * GAP) / 5
internal const val SIDE_W = (CW - 7 * CELL_W - 8 * GAP) / 2
internal const val Y_KEYS = SUG_H + SECTION
internal const val Y_ACT = Y_KEYS + 3 * CELL_H + 2 * GAP + SECTION

// Special keys (cursor ids)
internal const val KEY_CAPS = 30
internal const val KEY_RETURN = 38
internal const val KEY_DELETE = 40
internal const val KEY_SHIFT = 41
internal const val KEY_MODE = 42    // 123 / abc
internal const val KEY_SPACE = 43
internal const val KEY_LEFT = 44    // moves the text caret left
internal const val KEY_RIGHT = 45   // moves the text caret right

// Delete · Shift · 123 · Space · Left · Right   (widths + 5 gaps = CW, so the row is exactly as wide as the keys above)
internal val ACT_W = floatArrayOf(84f, 70f, 70f, 196f, 80f, 80f)
internal val ACT_X = FloatArray(ACT_W.size).also {
    var x = 0f
    for (i in ACT_W.indices) { it[i] = x; x += ACT_W[i] + GAP }
}

internal fun kw(r: Int, c: Int): Float = when (r) {
    0 -> SW
    3 -> if (c == 0 || c == 8) SIDE_W else CELL_W
    4 -> ACT_W[c]
    else -> CELL_W
}

internal fun kh(r: Int): Float = when (r) { 0 -> SUG_H; 4 -> ACT_H; else -> CELL_H }

internal fun kx(r: Int, c: Int): Float = when (r) {
    0 -> c * (SW + GAP)
    2 -> STEP / 2 + c * STEP
    3 -> if (c == 0) 0f else SIDE_W + GAP + (c - 1) * STEP
    4 -> ACT_X[c]
    else -> c * STEP
}

internal fun ky(r: Int): Float = when (r) { 0 -> 0f; 4 -> Y_ACT; else -> Y_KEYS + (r - 1) * (CELL_H + GAP) }

// ───────────── Labels ─────────────
private const val ABC = "qwertyuiopasdfghjklzxcvbnm"
private const val SYM1 = "1234567890@#&()-/:;.,?!'\"_"
// [ ] { } ^ % * + = ~  /  $ € £ ¥ \ | < > •  /  . , ? ! ' " `
private const val SYM2 = "[]{}^%*+=~\$\u20AC\u00A3\u00A5\\|<>\u2022.,?!'\"`"

/** Index into the 26-character label tables for a key in rows 1..3 (row 3 only uses columns 1..7). */
internal fun labelIndex(r: Int, c: Int): Int = when (r) { 1 -> c; 2 -> 10 + c; else -> 18 + c }

internal fun keyLabel(page: Page, upper: Boolean, r: Int, c: Int): String {
    val i = labelIndex(r, c)
    return when (page) {
        Page.LETTERS -> (if (upper) ABC[i].uppercaseChar() else ABC[i]).toString()
        Page.SYMBOLS -> SYM1[i].toString()
        Page.MORE_SYMBOLS -> SYM2[i].toString()
    }
}

/** The key at the left end of the bottom letter row: Caps lock on letters, page switch on the symbol pages. */
internal fun capsKeyLabel(page: Page, capsOn: Boolean): String = when (page) {
    Page.LETTERS -> if (capsOn) "CAPS" else "Caps"
    Page.SYMBOLS -> "#+="
    Page.MORE_SYMBOLS -> "123"
}

internal fun modeKeyLabel(page: Page): String = if (page == Page.LETTERS) "123" else "abc"
