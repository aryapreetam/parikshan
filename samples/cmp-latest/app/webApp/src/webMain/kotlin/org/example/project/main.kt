package org.example.project

import androidx.compose.ui.window.ComposeViewport
import androidx.compose.ui.window.ComposeViewportConfiguration

private fun configureViewport(configuration: ComposeViewportConfiguration) {
    configuration.isA11YEnabled = true
}

fun main() {
    ComposeViewport(configure = { configureViewport(this) }) {
        App()
    }
}