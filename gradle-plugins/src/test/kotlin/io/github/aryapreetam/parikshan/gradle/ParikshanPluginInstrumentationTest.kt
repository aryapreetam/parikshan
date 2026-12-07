package io.github.aryapreetam.parikshan.gradle

import org.gradle.testfixtures.ProjectBuilder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ParikshanPluginInstrumentationTest {

    @Test
    fun pluginAppliesAndRegistersE2ETask() {
        val project = ProjectBuilder.builder().build()
        project.plugins.apply("io.github.aryapreetam.parikshan")
        (project as org.gradle.api.internal.project.ProjectInternal).evaluate()
        val e2eTask = project.tasks.findByName("e2eTest")
        assertNotNull(e2eTask, "e2eTest task should be registered by the plugin")
        // Sanity check: the task type name should reference E2ETestTask
        assertTrue(e2eTask.javaClass.simpleName.contains("E2ETestTask") || e2eTask is E2ETestTask)
    }

    @Test
    fun wasmInstrumenterPreservesComposeViewportConfigurationAndInstrumentsConfigureCalls() {
        val input = """
            @file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
            package com.example.web

            import androidx.compose.ui.window.ComposeViewport
            import androidx.compose.ui.window.ComposeViewportConfiguration
            import kotlinx.browser.document

            fun configureViewport(config: ComposeViewportConfiguration) {
                config.isA11YEnabled = true
            }

            fun main() {
                ComposeViewport(
                    viewportContainer = document.getElementById("root")!!,
                    configure = { configureViewport(this) }
                ) {
                    App()
                }
            }
        """.trimIndent()

        val output = ParikshanSourceInstrumenter.instrumentWasmSource(input)

        assertTrue(output.contains("import io.github.aryapreetam.parikshan.ParikshanComposeViewport"))
        assertTrue(output.contains("import io.github.aryapreetam.parikshan.initializeParikshanWasm"))
        assertFalse(output.contains("import androidx.compose.ui.window.ComposeViewport\n"))
        assertTrue(output.contains("import androidx.compose.ui.window.ComposeViewportConfiguration"))
        assertTrue(output.contains("config: ComposeViewportConfiguration"))
        assertFalse(output.contains("ParikshanComposeViewportConfiguration"))
        assertTrue(output.contains("ParikshanComposeViewport("))
        assertTrue(output.contains("initializeParikshanWasm()"))
        // File annotation must stay before package and imports
        assertTrue(output.indexOf("@file:OptIn") < output.indexOf("package com.example.web"))
        assertTrue(output.indexOf("package com.example.web") < output.indexOf("import io.github.aryapreetam.parikshan.ParikshanComposeViewport"))
    }

    @Test
    fun wasmInstrumenterSkipsFilesThatOnlyReferenceComposeViewportConfiguration() {
        val input = """
            package com.example.web

            import androidx.compose.ui.window.ComposeViewportConfiguration

            fun defaultConfig(config: ComposeViewportConfiguration) {
                config.isA11YEnabled = true
            }
        """.trimIndent()

        val output = ParikshanSourceInstrumenter.instrumentWasmSource(input)
        assertEquals(input, output)
    }

    @Test
    fun iosInstrumenterPreservesComposeUIViewControllerConfigurationAndHandlesConfigure() {
        val input = """
            package com.example.ios

            import androidx.compose.ui.uikit.ComposeUIViewControllerConfiguration
            import androidx.compose.ui.window.ComposeUIViewController

            fun applyConfig(cfg: ComposeUIViewControllerConfiguration) {
                cfg.enforceStrictPlistSanityCheck = false
            }

            fun MainViewController() = ComposeUIViewController(configure = { applyConfig(this) }) {
                App()
            }
        """.trimIndent()

        val result = ParikshanSourceInstrumenter.instrumentIosSource(input)

        assertTrue(result.instrumentedController)
        assertFalse(result.instrumentedUiView)
        assertTrue(result.source.contains("import io.github.aryapreetam.parikshan.ParikshanUIViewController"))
        assertFalse(result.source.contains("import androidx.compose.ui.window.ComposeUIViewController\n"))
        assertTrue(result.source.contains("import androidx.compose.ui.uikit.ComposeUIViewControllerConfiguration"))
        assertTrue(result.source.contains("cfg: ComposeUIViewControllerConfiguration"))
        assertFalse(result.source.contains("ParikshanUIViewControllerConfiguration"))
        assertTrue(result.source.contains("ParikshanUIViewController(configure = { applyConfig(this) })"))
    }

    @Test
    fun iosInstrumenterHandlesStableComposeUIViewWithoutCorruptingConfiguration() {
        val input = """
            package com.example.ios

            import androidx.compose.ui.uikit.ComposeUIViewConfiguration
            import androidx.compose.ui.window.ComposeUIView

            fun applyViewConfig(cfg: ComposeUIViewConfiguration) {}

            fun MainComposeView() = ComposeUIView(configure = { applyViewConfig(this) }) {
                App()
            }
        """.trimIndent()

        val result = ParikshanSourceInstrumenter.instrumentIosSource(input)

        assertFalse(result.instrumentedController)
        assertTrue(result.instrumentedUiView)
        assertTrue(result.source.contains("import io.github.aryapreetam.parikshan.generated.ParikshanComposeUIView"))
        assertFalse(result.source.contains("import androidx.compose.ui.window.ComposeUIView\n"))
        assertTrue(result.source.contains("import androidx.compose.ui.uikit.ComposeUIViewConfiguration"))
        assertTrue(result.source.contains("cfg: ComposeUIViewConfiguration"))
        assertFalse(result.source.contains("ParikshanComposeUIViewConfiguration"))
        assertTrue(result.source.contains("ParikshanComposeUIView(configure = { applyViewConfig(this) })"))
    }

    @Test
    fun iosInstrumenterHandlesFullyQualifiedCalls() {
        val input = """
            package com.example.ios

            fun MainViewController() = androidx.compose.ui.window.ComposeUIViewController { App() }
            fun MainView() = androidx.compose.ui.window.ComposeUIView { App() }
        """.trimIndent()

        val result = ParikshanSourceInstrumenter.instrumentIosSource(input)

        assertTrue(result.instrumentedController)
        assertTrue(result.instrumentedUiView)
        assertFalse(result.source.contains("androidx.compose.ui.window.Parikshan"))
        assertTrue(result.source.contains("= ParikshanUIViewController { App() }"))
        assertTrue(result.source.contains("= ParikshanComposeUIView { App() }"))
    }
}

