package com.nexus.music.desktop.video

import com.nexus.music.desktop.audio.FxToolkit
import javafx.scene.Scene
import javafx.scene.input.KeyCode
import javafx.scene.layout.StackPane
import javafx.scene.media.Media
import javafx.scene.media.MediaPlayer
import javafx.scene.media.MediaView
import javafx.scene.paint.Color
import javafx.scene.text.Text
import javafx.stage.Stage

/**
 * Music video opens in its own JavaFX window.
 *
 * Embedding a JavaFX surface inside the Compose canvas is possible but fragile; a separate
 * window is simpler, and a video is a foreground activity anyway.
 */
object VideoWindow {

    fun open(title: String, streamUrl: String, onClosed: () -> Unit = {}) {
        FxToolkit.run {
            runCatching {
                val mediaPlayer = MediaPlayer(Media(streamUrl))
                val view = MediaView(mediaPlayer).apply { isPreserveRatio = true }

                val root = StackPane(view).apply {
                    style = "-fx-background-color: black;"
                }
                view.fitWidthProperty().bind(root.widthProperty())
                view.fitHeightProperty().bind(root.heightProperty())

                val status = Text("").apply { fill = Color.web("#FF7A9C") }
                root.children.add(status)

                mediaPlayer.setOnError {
                    status.text = mediaPlayer.error?.message ?: "This video stream could not be played."
                }

                val scene = Scene(root, 960.0, 540.0, Color.BLACK)
                val stage = Stage().apply {
                    this.title = title
                    this.scene = scene
                }

                root.setOnMouseClicked {
                    if (mediaPlayer.status == MediaPlayer.Status.PLAYING) {
                        mediaPlayer.pause()
                    } else {
                        mediaPlayer.play()
                    }
                }
                scene.setOnKeyPressed { event ->
                    when (event.code) {
                        KeyCode.ESCAPE -> stage.close()
                        KeyCode.SPACE ->
                            if (mediaPlayer.status == MediaPlayer.Status.PLAYING) {
                                mediaPlayer.pause()
                            } else {
                                mediaPlayer.play()
                            }
                        else -> Unit
                    }
                }
                stage.setOnHidden {
                    runCatching { mediaPlayer.stop() }
                    runCatching { mediaPlayer.dispose() }
                    onClosed()
                }

                stage.show()
                mediaPlayer.play()
            }
        }
    }
}
