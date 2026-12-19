package com.example.tvkeyboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DemoBg = Brush.verticalGradient(listOf(Color(0xFF16213E), Color(0xFF05060A)))

@Composable
fun SearchDemoScreen() {
    val kb = rememberKbState()
    var open by remember { mutableStateOf(true) }
    var submitted by remember { mutableStateOf("") }
    val openBtn = remember { FocusRequester() }
    LaunchedEffect(open) { if (!open) openBtn.requestFocus() } // BACK / Return hands focus to a real target

    Box(Modifier.fillMaxSize().background(DemoBg)) {
        BasicText(
            text = kb.text.ifEmpty { "Search movies, shows, genres" },
            modifier = Modifier.align(if (kb.onRight) Alignment.TopStart else Alignment.TopEnd).padding(40.dp),
            style = if (kb.text.isEmpty()) BigDim else Big,
            maxLines = 2,
        )
        if (open) {
            AppleTvKeyboard(
                state = kb,
                onDismiss = { open = false },
                onSubmit = { q -> if (q.isNotEmpty()) { submitted = q; open = false } },
            )
        } else {
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                if (submitted.isNotEmpty()) BasicText("Results for “$submitted”", style = Big, maxLines = 1)
                BasicText(
                    "Press OK to open keyboard",
                    modifier = Modifier.focusRequester(openBtn).clickable { open = true }.padding(24.dp),
                    style = T2,
                )
            }
        }
    }
}
