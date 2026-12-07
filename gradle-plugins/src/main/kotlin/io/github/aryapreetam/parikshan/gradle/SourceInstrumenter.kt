package io.github.aryapreetam.parikshan.gradle

import org.gradle.api.Action
import org.gradle.api.Named
import org.gradle.api.NamedDomainObjectContainer
import org.gradle.api.Project
import org.gradle.api.Task
import org.gradle.api.file.SourceDirectorySet
import org.gradle.api.logging.Logger
import org.gradle.api.tasks.TaskProvider
import java.io.File

internal fun Project.registerParikshanIosBootSource(
  iosProjectDir: File,
  logger: Logger,
  sessionToken: String
): TaskProvider<Task> {
  val generatedDirProp = layout.buildDirectory.dir("parikshan/generated-ios-main")
  val projDir = layout.projectDirectory
  val prepareTask =
    tasks.register("prepareParikshanIosBootSource", ParikshanPrepareIosSourceTask::class.java)
  prepareTask.configure {
    group = "verification"
    this.iosProjectDir.set(projDir.asFile)
    val mainDir = File(projDir.asFile, "src/iosMain/kotlin")
    if (mainDir.exists()) {
      this.iosMainDir.set(mainDir)
    }
    this.generatedDir.set(generatedDirProp.get().asFile)
  }

  val generatedDir = generatedDirProp.get().asFile
  replaceIosMainSourceDirWhenAvailable(generatedDir)
  tasks.matching {
    it.name.contains("compileKotlinIos", ignoreCase = true) ||
      it.name.contains("link", ignoreCase = true) && it.name.contains("FrameworkIos", ignoreCase = true) ||
      it.name.contains("embedAndSign", ignoreCase = true)
  }.configureEach {
    dependsOn(prepareTask)
    inputs.dir(prepareTask.flatMap { (it as ParikshanPrepareIosSourceTask).generatedDir })
  }
  @Suppress("UNCHECKED_CAST")
  return prepareTask as TaskProvider<Task>
}

internal fun Project.registerParikshanWasmBootSource(
  logger: Logger,
  wasmAppProject: Project = this
): TaskProvider<Task> {
  val generatedDirProp = wasmAppProject.layout.buildDirectory.dir("parikshan/generated-wasm-main")
  val projDir = wasmAppProject.layout.projectDirectory
  val prepareTask =
    wasmAppProject.tasks.register("prepareParikshanWasmBootSource", ParikshanPrepareWasmSourceTask::class.java)
  prepareTask.configure {
    group = "verification"
    this.projectDir.set(projDir.asFile)
    this.generatedDir.set(generatedDirProp.get().asFile)
    
    wasmAppProject.plugins.withId("org.jetbrains.kotlin.multiplatform") {
      KmpWasmSourceResolver.resolveWasmSources(wasmAppProject, this@configure.sourceFiles)
    }
  }

  val generatedDir = generatedDirProp.get().asFile
  wasmAppProject.replaceWasmMainSourceDirWhenAvailable(generatedDir)
  wasmAppProject.tasks.matching {
    !it.name.startsWith("clean", ignoreCase = true) &&
    (it.name.contains("compileKotlinWasmJs", ignoreCase = true) ||
      it.name.contains("wasmJsBrowser", ignoreCase = true))
  }.configureEach {
    dependsOn(prepareTask)
    inputs.dir(generatedDir)
  }
  @Suppress("UNCHECKED_CAST")
  return prepareTask as TaskProvider<Task>
}

private fun Project.replaceWasmMainSourceDirWhenAvailable(generatedDir: File) {
  val projectLogger = logger
  
  plugins.withId("org.jetbrains.kotlin.multiplatform") {
    val activeSourceSet = KmpWasmSourceResolver.resolveWasmMainSourceSet(this@replaceWasmMainSourceDirWhenAvailable)
    if (activeSourceSet != null) {
      projectLogger.lifecycle("Parikshan Wasm: Dynamic resolution found active Wasm target source set '${activeSourceSet.name}'. Replacing with generated sources.")
      replaceKotlinSourceDirs(activeSourceSet, generatedDir)
    }
  }
}

private fun Project.replaceIosMainSourceDirWhenAvailable(generatedDir: File) {
  val kmp = extensions.findByName("kotlin") ?: return
  @Suppress("UNCHECKED_CAST")
  val sourceSets =
    kmp.javaClass.getMethod("getSourceSets").invoke(kmp) as NamedDomainObjectContainer<Any>
  sourceSets.all(
    object : Action<Any> {
      override fun execute(sourceSet: Any) {
        val name = (sourceSet as? Named)?.name
        if (name == "iosMain") {
          replaceKotlinSourceDirs(sourceSet, generatedDir)
        }
      }
    }
  )
}

private fun Project.replaceKotlinSourceDirs(
  sourceSet: Any,
  generatedDir: File
) {
  val name = (sourceSet as? org.gradle.api.Named)?.name ?: "unknown"
  val kotlinSrc = sourceSet.javaClass.getMethod("getKotlin").invoke(sourceSet) as SourceDirectorySet
  val physicalSrcDirPrefix = File(projectDir, "src/$name").absolutePath

  kotlinSrc.exclude(object : org.gradle.api.specs.Spec<org.gradle.api.file.FileTreeElement> {
    override fun isSatisfiedBy(element: org.gradle.api.file.FileTreeElement): Boolean {
      return element.file.absolutePath.startsWith(physicalSrcDirPrefix)
    }
  })

  kotlinSrc.srcDirs(generatedDir)
  logger.lifecycle("Parikshan: Configured source set '$name' for project '${this.path}'. Added source dir: ${generatedDir.absolutePath}")
}

internal data class IosInstrumentationResult(
  val source: String,
  val instrumentedController: Boolean,
  val instrumentedUiView: Boolean,
) {
  val modified: Boolean get() = instrumentedController || instrumentedUiView
}

internal object ParikshanSourceInstrumenter {
  private val PACKAGE_LINE_REGEX = Regex("""(?m)^package\s+[a-zA-Z0-9_.]+\s*(?:\r?\n|$)""")
  private val FILE_ANNOTATION_PREFIX_REGEX = Regex("""\A(?:\s*@file:[^\r\n]+\r?\n)+""")

  private val COMPOSE_VIEWPORT_TOKEN_REGEX = Regex("""\bComposeViewport\b""")
  private val COMPOSE_VIEWPORT_IMPORT_REGEX = Regex("""(?m)^import\s+androidx\.compose\.ui\.window\.ComposeViewport\s*(?:\r?\n|$)""")
  private val COMPOSE_VIEWPORT_FQN_REGEX = Regex("""\bandroidx\.compose\.ui\.window\.ComposeViewport\b""")
  private val MAIN_BLOCK_REGEX = Regex("""\bfun\s+main\s*\([^)]*\)\s*\{""")

  private val COMPOSE_UI_VIEW_CONTROLLER_TOKEN_REGEX = Regex("""\bComposeUIViewController\b""")
  private val COMPOSE_UI_VIEW_CONTROLLER_IMPORT_REGEX = Regex("""(?m)^import\s+androidx\.compose\.ui\.window\.ComposeUIViewController\s*(?:\r?\n|$)""")
  private val COMPOSE_UI_VIEW_CONTROLLER_FQN_REGEX = Regex("""\bandroidx\.compose\.ui\.window\.ComposeUIViewController\b""")

  private val COMPOSE_UI_VIEW_TOKEN_REGEX = Regex("""\bComposeUIView\b""")
  private val COMPOSE_UI_VIEW_IMPORT_REGEX = Regex("""(?m)^import\s+androidx\.compose\.ui\.window\.ComposeUIView\s*(?:\r?\n|$)""")
  private val COMPOSE_UI_VIEW_FQN_REGEX = Regex("""\bandroidx\.compose\.ui\.window\.ComposeUIView\b""")

  fun instrumentIosSource(source: String): IosInstrumentationResult {
    val hasController = COMPOSE_UI_VIEW_CONTROLLER_TOKEN_REGEX.containsMatchIn(source)
    val hasUiView = COMPOSE_UI_VIEW_TOKEN_REGEX.containsMatchIn(source)
    if (!hasController && !hasUiView) {
      return IosInstrumentationResult(source, instrumentedController = false, instrumentedUiView = false)
    }

    var result = source
    if (hasController) {
      result = result
        .replace(COMPOSE_UI_VIEW_CONTROLLER_IMPORT_REGEX, "")
        .replace(COMPOSE_UI_VIEW_CONTROLLER_FQN_REGEX, "ParikshanUIViewController")
        .replace(COMPOSE_UI_VIEW_CONTROLLER_TOKEN_REGEX, "ParikshanUIViewController")
      result = addKotlinImport(result, "import io.github.aryapreetam.parikshan.ParikshanUIViewController")
    }
    if (hasUiView) {
      result = result
        .replace(COMPOSE_UI_VIEW_IMPORT_REGEX, "")
        .replace(COMPOSE_UI_VIEW_FQN_REGEX, "ParikshanComposeUIView")
        .replace(COMPOSE_UI_VIEW_TOKEN_REGEX, "ParikshanComposeUIView")
      result = addKotlinImport(result, "import io.github.aryapreetam.parikshan.generated.ParikshanComposeUIView")
    }
    return IosInstrumentationResult(
      source = result,
      instrumentedController = hasController,
      instrumentedUiView = hasUiView,
    )
  }

  fun composeUIViewShimSource(): String =
    """
    package io.github.aryapreetam.parikshan.generated

    import androidx.compose.runtime.Composable
    import androidx.compose.ui.ExperimentalComposeUiApi
    import androidx.compose.ui.uikit.ComposeUIViewConfiguration
    import androidx.compose.ui.window.ComposeUIView
    import io.github.aryapreetam.parikshan.ParikshanIosHostContent
    import io.github.aryapreetam.parikshan.server.IosServer
    import platform.UIKit.UIView

    @OptIn(ExperimentalComposeUiApi::class)
    @Suppress("FunctionName")
    internal fun ParikshanComposeUIView(content: @Composable () -> Unit): UIView {
      IosServer.startIfNeeded()
      return ComposeUIView {
        ParikshanIosHostContent(content)
      }
    }

    @OptIn(ExperimentalComposeUiApi::class)
    @Suppress("FunctionName")
    internal fun ParikshanComposeUIView(
      configure: ComposeUIViewConfiguration.() -> Unit = {},
      content: @Composable () -> Unit,
    ): UIView {
      IosServer.startIfNeeded()
      return ComposeUIView(configure = configure) {
        ParikshanIosHostContent(content)
      }
    }
    """.trimIndent() + "\n"

  fun instrumentWasmSource(source: String): String {
    if (!COMPOSE_VIEWPORT_TOKEN_REGEX.containsMatchIn(source)) {
      return source
    }

    var result = source
      .replace(COMPOSE_VIEWPORT_IMPORT_REGEX, "")
      .replace(COMPOSE_VIEWPORT_FQN_REGEX, "ParikshanComposeViewport")
      .replace(COMPOSE_VIEWPORT_TOKEN_REGEX, "ParikshanComposeViewport")

    result = addKotlinImport(result, "import io.github.aryapreetam.parikshan.ParikshanComposeViewport")
    result = addKotlinImport(result, "import io.github.aryapreetam.parikshan.initializeParikshanWasm")

    if (!result.contains("initializeParikshanWasm()")) {
      val mainMatch = MAIN_BLOCK_REGEX.find(result)
      if (mainMatch != null) {
        result = result.replaceRange(
          mainMatch.range.last + 1,
          mainMatch.range.last + 1,
          "\n  initializeParikshanWasm()\n"
        )
      }
    }

    return result
  }

  private fun addKotlinImport(source: String, importLine: String): String {
    if (Regex("""(?m)^${Regex.escape(importLine)}\s*$""").containsMatchIn(source)) {
      return source
    }
    val packageMatch = PACKAGE_LINE_REGEX.find(source)
    if (packageMatch != null) {
      val insertAt = packageMatch.range.last + 1
      val prefix = if (source.substring(0, insertAt).endsWith("\n")) "" else "\n"
      return source.replaceRange(insertAt, insertAt, "$prefix$importLine\n")
    }
    val fileAnnotationMatch = FILE_ANNOTATION_PREFIX_REGEX.find(source)
    if (fileAnnotationMatch != null) {
      val insertAt = fileAnnotationMatch.range.last + 1
      return source.replaceRange(insertAt, insertAt, "$importLine\n")
    }
    return "$importLine\n$source"
  }
}
