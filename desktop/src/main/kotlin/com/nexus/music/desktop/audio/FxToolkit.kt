package com.nexus.music.desktop.audio

import javafx.application.Platform
import java.util.concurrent.atomic.AtomicBoolean

/**
 * JavaFX supplies the codecs; Compose supplies the UI. The toolkit is started by hand
 * rather than by extending Application, which is what lets the two share one process.
 */
object FxToolkit {
    private val started = AtomicBoolean(false)

    fun ensureStarted() {
        if (started.compareAndSet(false, true)) {
            runCatching { Platform.startup {} }
            // Closing a video window must not tear down the toolkit.
            Platform.setImplicitExit(false)
        }
    }

    fun run(block: () -> Unit) {
        ensureStarted()
        Platform.runLater(block)
    }
}
