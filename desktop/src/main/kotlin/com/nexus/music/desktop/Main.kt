package com.nexus.music.desktop

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.nexus.music.desktop.ui.App
import com.nexus.music.desktop.ui.NexusTheme

fun main() {
    NexusEnv.bootstrap()

    application {
        val scope = rememberCoroutineScope()
        val model = remember { AppModel(scope) }
        LaunchedEffect(Unit) { model.bootstrap() }

        Window(
            onCloseRequest = {
                model.shutdown()
                exitApplication()
            },
            title = "Nexus",
            state = rememberWindowState(width = 1180.dp, height = 780.dp),
            icon = remember { loadWindowIcon() },
        ) {
            NexusTheme { App(model) }
        }
    }
}

private fun loadWindowIcon(): BitmapPainter? = runCatching {
    val bytes = NexusEnv::class.java.getResourceAsStream("/icon.png")?.readBytes() ?: return null
    BitmapPainter(org.jetbrains.skia.Image.makeFromEncoded(bytes).toComposeImageBitmap())
}.getOrNull()
