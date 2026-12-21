package com.example.tvkeyboard

import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** What the keyboard does to the app's text field. Implemented by [TvImeService]. */
interface KeyOutput {
    /** Insert [text] at the caret. */
    fun type(text: String)

    /** Backspace (deletes the selection if there is one). */
    fun deleteBack()

    /** Move the text caret one character: -1 = left, +1 = right. Does nothing at the start / end of the text. */
    fun moveCaret(delta: Int)

    /** Return key: runs the field's editor action (Search / Go / Done ...) or inserts a new line. */
    fun submit()

    /** Replace the last [prefixLength] characters before the caret with [replacement] plus a space. */
    fun completeWord(prefixLength: Int, replacement: String)
}

enum class Dir { LEFT, RIGHT, UP, DOWN }

/**
 * All keyboard logic: which key is focused, Shift / Caps / page state, suggestions.
 * It never touches Android: every effect on the text field goes through [KeyOutput].
 */
@Stable
class KbState(private val keywords: Keywords, private val out: KeyOutput) {
    var cursor by mutableIntStateOf(10)       // starts on "q"
        private set
    var pressed by mutableStateOf(false)
        private set
    var page by mutableStateOf(Page.LETTERS)
        private set
    var shift by mutableStateOf(false)        // one letter, then back to lower case
        private set
    var caps by mutableStateOf(false)         // stays on until pressed again
        private set
    var returnLabel by mutableStateOf("Return")
        private set

    private var suggestionsOn by mutableStateOf(true)
    private var wordPrefix by mutableStateOf("")
    private var returnId = 10                 // focus memory: the key we left to enter the suggestion bar

    /** Shift flips Caps (like a physical keyboard): Caps + Shift types a lower-case letter. */
    val upper: Boolean get() = shift != caps

    val suggestions: List<String> by derivedStateOf {
        val p = wordPrefix
        if (!suggestionsOn || p.isEmpty()) emptyList<String>()
        else keywords.suggest(p.lowercase()).map { matchCase(p, it) }
    }

    /** A new text field got focus. */
    fun startInput(startOnSymbols: Boolean, returnKeyLabel: String, suggest: Boolean) {
        page = if (startOnSymbols) Page.SYMBOLS else Page.LETTERS
        shift = false
        caps = false
        pressed = false
        returnLabel = returnKeyLabel
        suggestionsOn = suggest
        wordPrefix = ""
        cursor = 10
        returnId = 10
    }

    fun cancelPress() { pressed = false }

    /** The letters right before the caret (the word being typed). Called by the service after every edit. */
    fun updateWord(prefix: String) {
        wordPrefix = prefix
        if (cursor < 10 && cursor % 10 >= suggestions.size) cursor = returnId // suggestion row emptied
    }

    private fun cols(r: Int) = when (r) { 0 -> suggestions.size; 1 -> 10; 4 -> ACT_W.size; else -> 9 }

    /**
     * D-pad move. Returns true when the keyboard used the key, false when the app should get it
     * (UP from the top row, so focus can leave the keyboard instead of being trapped in it).
     */
    fun move(dir: Dir): Boolean {
        val r = cursor / 10
        val c = cursor % 10
        return when (dir) {
            Dir.LEFT -> { if (c > 0) cursor -= 1; true }
            Dir.RIGHT -> { if (c < cols(r) - 1) cursor += 1; true }
            Dir.UP -> vertical(r, c, -1)
            Dir.DOWN -> { vertical(r, c, 1); true }
        }
    }

    private fun vertical(r: Int, c: Int, d: Int): Boolean {
        val t = r + d
        if (t < 0 || t > 4 || cols(t) == 0) return false
        if (r == 0) { cursor = returnId; return true }   // leaving suggestions: back to the exact key we came from
        if (t == 0) returnId = cursor
        val cx = kx(r, c) + kw(r, c) / 2                 // otherwise: the nearest key by horizontal centre
        var best = 0
        var bd = Float.MAX_VALUE
        for (i in 0 until cols(t)) {
            val dx = kotlin.math.abs(kx(t, i) + kw(t, i) / 2 - cx)
            if (dx < bd) { bd = dx; best = i }
        }
        cursor = t * 10 + best
        return true
    }

    /**
     * The remote's OK button. Holding OK repeats Delete and the two caret keys; every other key fires once.
     */
    fun press(down: Boolean, repeatCount: Int) {
        pressed = down
        if (down && (repeatCount == 0 || cursor == KEY_DELETE || cursor == KEY_LEFT || cursor == KEY_RIGHT)) activate()
    }

    private fun activate() {
        val r = cursor / 10
        val c = cursor % 10
        when {
            r == 0 -> suggestions.getOrNull(c)?.let {
                out.completeWord(wordPrefix.length, it)
                shift = false
            }
            cursor == KEY_DELETE -> out.deleteBack()
            cursor == KEY_SHIFT -> if (page == Page.LETTERS) shift = !shift
            cursor == KEY_MODE -> page = if (page == Page.LETTERS) Page.SYMBOLS else Page.LETTERS
            cursor == KEY_SPACE -> out.type(" ")
            cursor == KEY_LEFT -> out.moveCaret(-1)
            cursor == KEY_RIGHT -> out.moveCaret(1)
            cursor == KEY_CAPS -> when (page) {
                Page.LETTERS -> caps = !caps
                Page.SYMBOLS -> page = Page.MORE_SYMBOLS
                Page.MORE_SYMBOLS -> page = Page.SYMBOLS
            }
            cursor == KEY_RETURN -> out.submit()
            else -> {
                out.type(keyLabel(page, upper, r, c))
                if (shift) shift = false
            }
        }
    }

    private fun matchCase(typed: String, word: String): String = when {
        typed.length > 1 && typed.all { it.isUpperCase() } -> word.uppercase()
        typed.first().isUpperCase() -> word.replaceFirstChar { it.uppercaseChar() }
        else -> word
    }
}
