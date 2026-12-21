package com.example.tvkeyboard

import android.inputmethodservice.InputMethodService
import android.text.InputType
import android.view.InputDevice
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy

/**
 * The system keyboard. Android shows it whenever any app focuses a text field (once it is enabled and selected),
 * the remote's D-pad arrives in [onKeyDown] / [onKeyUp], and every edit goes to the app through the InputConnection.
 */
class TvImeService : InputMethodService(), KeyOutput {

    private val host = ImeLifecycleHost()
    private val kb = KbState(DefaultKeywords, this)
    private val swallowedUps = HashSet<Int>()   // key-ups whose key-down we used, so the app never sees half a key press

    override fun onCreate() {
        super.onCreate()
        host.create()
    }

    override fun onDestroy() {
        host.destroy()
        super.onDestroy()
    }

    override fun onCreateInputView(): View {
        // Compose looks for its owners by walking up from the window's content, so they go on the decor view too.
        window.window?.decorView?.let { host.install(it) }
        val view = ComposeView(this)
        host.install(view)
        view.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        view.setContent { TvKeyboardPanel(kb) }
        return view
    }

    // A TV remote is not a hardware keyboard: always show the on-screen keyboard, and never the full-screen extract view.
    override fun onEvaluateInputViewShown(): Boolean = true
    override fun onEvaluateFullscreenMode(): Boolean = false

    override fun onStartInputView(info: EditorInfo, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        val type = info.inputType
        val cls = type and InputType.TYPE_MASK_CLASS
        val variation = type and InputType.TYPE_MASK_VARIATION
        val numeric = cls == InputType.TYPE_CLASS_NUMBER ||
            cls == InputType.TYPE_CLASS_PHONE ||
            cls == InputType.TYPE_CLASS_DATETIME
        val suggest = cls == InputType.TYPE_CLASS_TEXT &&
            (type and InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS) == 0 &&
            variation != InputType.TYPE_TEXT_VARIATION_PASSWORD &&
            variation != InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD &&
            variation != InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD &&
            variation != InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS &&
            variation != InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS &&
            variation != InputType.TYPE_TEXT_VARIATION_URI
        kb.startInput(numeric, returnLabelFor(info), suggest)
        swallowedUps.clear()
        refreshWord()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        super.onFinishInputView(finishingInput)
        kb.cancelPress()
        swallowedUps.clear()
    }

    override fun onUpdateSelection(
        oldSelStart: Int, oldSelEnd: Int, newSelStart: Int, newSelEnd: Int, candidatesStart: Int, candidatesEnd: Int,
    ) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        refreshWord() // the caret moved (by us or by the app): the word under it changed
    }

    // ───────────── Remote control ─────────────

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (isInputViewShown && handleDown(keyCode, event)) {
            swallowedUps.add(keyCode)
            return true
        }
        return super.onKeyDown(keyCode, event) // BACK hides the keyboard; everything else goes on to the app
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        if (swallowedUps.remove(keyCode)) {
            if (isOkKey(keyCode)) kb.press(false, 0)
            return true
        }
        return super.onKeyUp(keyCode, event)
    }

    private fun handleDown(keyCode: Int, event: KeyEvent): Boolean = when (keyCode) {
        KeyEvent.KEYCODE_DPAD_LEFT -> kb.move(Dir.LEFT)
        KeyEvent.KEYCODE_DPAD_RIGHT -> kb.move(Dir.RIGHT)
        KeyEvent.KEYCODE_DPAD_UP -> kb.move(Dir.UP)       // false from the top row: focus leaves the keyboard
        KeyEvent.KEYCODE_DPAD_DOWN -> kb.move(Dir.DOWN)
        KeyEvent.KEYCODE_DPAD_CENTER -> { kb.press(true, event.repeatCount); true }
        KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER ->
            // A real keyboard's Enter belongs to the app; only a remote's OK button presses our focused key.
            if (event.device?.keyboardType != InputDevice.KEYBOARD_TYPE_ALPHABETIC) { kb.press(true, event.repeatCount); true } else false
        else -> false
    }

    private fun isOkKey(keyCode: Int) =
        keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER

    // ───────────── KeyOutput: edits sent to the focused text field ─────────────

    override fun type(text: String) {
        currentInputConnection?.commitText(text, 1)
        refreshWord()
    }

    override fun deleteBack() {
        val ic = currentInputConnection ?: return
        if (ic.getSelectedText(0).isNullOrEmpty()) sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL) else ic.commitText("", 1)
        refreshWord()
    }

    override fun moveCaret(delta: Int) {
        val ic = currentInputConnection ?: return
        // Check there is text on that side first: at the very start / end a DPAD key would move app focus away instead.
        if (delta < 0) {
            if (!ic.getTextBeforeCursor(1, 0).isNullOrEmpty()) sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_LEFT)
        } else {
            if (!ic.getTextAfterCursor(1, 0).isNullOrEmpty()) sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_RIGHT)
        }
        refreshWord()
    }

    override fun completeWord(prefixLength: Int, replacement: String) {
        val ic = currentInputConnection ?: return
        ic.beginBatchEdit()
        ic.deleteSurroundingText(prefixLength, 0)
        ic.commitText("$replacement ", 1)
        ic.endBatchEdit()
        refreshWord()
    }

    override fun submit() {
        val ic = currentInputConnection ?: return
        val info = currentInputEditorInfo
        val options = info?.imeOptions ?: 0
        val action = options and EditorInfo.IME_MASK_ACTION
        val noEnterAction = (options and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0
        when {
            noEnterAction || action == EditorInfo.IME_ACTION_NONE -> sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER) // new line
            info != null && !info.actionLabel.isNullOrEmpty() -> ic.performEditorAction(info.actionId)           // custom action
            else -> ic.performEditorAction(action)                                                              // Search, Go, Done ...
        }
    }

    // ───────────── Helpers ─────────────

    /** The letters just before the caret feed the suggestion bar (nothing while the caret is inside a word). */
    private fun refreshWord() {
        val ic = currentInputConnection
        if (ic == null) {
            kb.updateWord("")
            return
        }
        val before = ic.getTextBeforeCursor(MAX_WORD, 0)?.toString().orEmpty()
        val after = ic.getTextAfterCursor(1, 0)?.toString().orEmpty()
        val insideWord = after.isNotEmpty() && after[0].isLetterOrDigit()
        kb.updateWord(if (insideWord) "" else before.takeLastWhile { it.isLetter() })
    }

    private fun returnLabelFor(info: EditorInfo): String {
        val custom = info.actionLabel
        if (!custom.isNullOrEmpty()) return custom.toString()
        if ((info.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0) return "Return"
        return when (info.imeOptions and EditorInfo.IME_MASK_ACTION) {
            EditorInfo.IME_ACTION_GO -> "Go"
            EditorInfo.IME_ACTION_SEARCH -> "Search"
            EditorInfo.IME_ACTION_SEND -> "Send"
            EditorInfo.IME_ACTION_NEXT -> "Next"
            EditorInfo.IME_ACTION_DONE -> "Done"
            EditorInfo.IME_ACTION_PREVIOUS -> "Prev"
            else -> "Return"
        }
    }

    private companion object {
        const val MAX_WORD = 32
    }
}
