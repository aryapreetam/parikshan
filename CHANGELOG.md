# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).


## [0.1.1] - 2026-12-07

### Changes
- chore: update CI workflows and dependencies for CMP 1.13

## [0.1.0] - 2026-11-27

### Added
- **Multi-Instance & Multi-Target E2E Testing (Desktop & Wasm) ([#39](https://github.com/aryapreetam/parikshan/pull/39))**: Drive multiple isolated Desktop JVM processes and/or Web (Wasm) browser contexts from a single test with `E2EMultiInstanceScope`, `inParallel { ... }`, and per-actor failure screenshots.

```kotlin
// Multi-instance (Desktop or Wasm)
@Test
fun testChat() = e2eTest("alice", "bob") { (alice, bob) ->
  alice.input("chat_input", "Hello Bob!")
  alice.click("chat_send_button")
  bob.assertVisible("alice: Hello Bob!")
}

// Multi-target (Desktop JVM <-> Web Wasm)
@Test
fun testCrossPlatformChat() = e2eTest(
  instances = mapOf("alice" to Target.Desktop, "bob" to Target.Wasm)
) { (alice, bob) ->
  alice.input("chat_input", "Hello from Desktop!")
  alice.click("chat_send_button")
  bob.assertVisible("alice: Hello from Desktop!")
}
```

- **Docs & Samples**: Added [Multi-Instance](https://aryapreetam.github.io/parikshan/features/multi-instance/) and [Multi-Target](https://aryapreetam.github.io/parikshan/features/multi-target/) guides, `docs/llms.txt`, and live examples in `samples/multiplatform-showcase` and `samples/cmp-latest`.

### Fixed & Resolved Issues
- **`e2eDesktopTest --tests`**: Registered both `e2eDesktopTest` and `e2eJvmTest` as Gradle `Test` tasks supporting `--tests` filtering.
- **Wasm Video & Viewport**: Fixed single-instance Wasm video capture on shutdown and disabled fixed viewport emulation in headed multi-instance runs so bottom UI controls are not clipped.
- **Windows Paths**: Escaped backslashes in `SessionStore` JSON and resolved `java.exe` with process-tree cleanup on Windows.

### Scope & Limitations
- Desktop (JVM) and Web (Wasm) only in `0.1.0` (Android and iOS multi-target planned for `0.2.0`).
- Actor names must be declared as string literals in `e2eTest(...)`; video recording is skipped during multi-instance/multi-target runs. See [Known Limitations](https://aryapreetam.github.io/parikshan/getting-started/known-limitations/).

## [0.0.13] - 2026-11-23

### Fixed & Resolved Issues
- **Android SAF Destination Writes ([#32](https://github.com/aryapreetam/parikshan/issues/32))**: Added Storage Access Framework create, write, rename, and delete support with app-sandbox staging in `ParikshanFileProvider` and `ParikshanDocumentStore` so destination-picker flows (e.g. file export/copy) work under `withFilePicker`.
- **iOS Pre-Populated Text Input Clearing ([#33](https://github.com/aryapreetam/parikshan/issues/33))**: Fixed `input()` on iOS to resolve pre-populated text fields via `EditableText` matching and bounded deletion so existing text is cleared without stalling on the main thread.

### Plugin & Tooling
- **Playwright Browser Cache Skip**: Added an up-to-date marker check (and `PLAYWRIGHT_SKIP_BROWSER_DOWNLOAD` support) to `installPlaywrightBrowsers` so Chromium is not re-downloaded when already present locally.
- **Dynamic Plugin Version Fallback**: Generated the Gradle plugin fallback version directly from `gradle.properties` instead of hardcoding a version string.
- **KDoc Link Fixes**: Qualified `E2ETestScope.withFilePicker` and `E2ETestScope.withFilePickerCancel` references in `PickerNotOpenedException` to resolve Dokka link warnings.

## [0.0.12] - 2026-11-18

### Fixed & Resolved Issues
- **Android Directory Picker Support ([#29](https://github.com/aryapreetam/parikshan/issues/29))**: Fixed directory picker automation (`withFilePicker`) on Android to support recursive directory traversal and sub-file reading with libraries like FileKit.
- **Wasm State Synchronization**: Synchronized Compose snapshot state after semantic actions on Wasm to prevent timing flakes in CI.
- **Selector Parity**: Fixed negative indexing (`atIndex(-1)`) on Wasm to match Desktop and Android behavior.
- **Gradle Test Reporting**: Fixed an issue where test failures on Windows runners could be misattributed to adjacent test classes in multi-class runs.

## [0.0.11] - 2026-10-15

### Added
- **Native File & Photo Picker Automation**: Added declarative `withFilePicker(paths)` and `withFilePickerCancel()` extensions on `E2ETestScope` to automate file and photo dialogs without modal window deadlocks.
- **Desktop JVM Interception**: Added Java Agent (`ParikshanAgent`) bytecode instrumentation on `java.awt.Dialog.show()` to intercept AWT `FileDialog` and Swing `JFileChooser` synchronously on the EDT before native Cocoa/Win32 modal loops engage.
- **Web WasmJs File Chooser**: Hooked Playwright `page.onFileChooser` to attach virtual file payloads to browser file inputs without spawning native operating system dialogs.
- **Android In-App Interception**: Added `AndroidFilePickerWatcher` and `ParikshanFileProvider` to intercept `ActivityResultContracts` (`GetContent`, `GetMultipleContents`, `OpenDocument`, `OpenMultipleDocuments`, `PickVisualMedia`, `OpenDocumentTree`) and dispatch synthetic `content://` URIs with granted read permissions.
- **iOS In-App Interception**: Added `IosFilePickerWatcher` to intercept `UIViewController.presentViewController` for `UIDocumentPickerViewController` and `PHPickerViewController` via dynamic runtime subclassing.
- **Unified Fixture Path Resolution**: Added `PickerPathResolver` to automatically resolve test fixtures across exact paths, module roots, `src/commonTest/resources/`, `src/test/resources/`, and Android asset folders.
- **Host-to-Device Asset Staging**: Automated file pushing to Android device storage (`adb push`) and iOS simulator media staging (`simctl addmedia` and app container copy).

### Fixed & Resolved Issues
- **Disabled Control Protection ([#25](https://github.com/aryapreetam/parikshan/issues/25))**: Rejected click actions on disabled semantic nodes with actionable diagnostics instead of executing clicks.
- **Selector Text Priority ([#24](https://github.com/aryapreetam/parikshan/issues/24))**: Prioritized `editableText` over `contentDescription` in direct text resolution to prevent selector matching mismatches on text inputs.
- **Android Showcase LaunchMode**: Removed `android:launchMode="singleInstance"` from multiplatform-showcase Android manifest to prevent `ActivityTaskManager` from cancelling pending activity results (`RESULT_CANCELED`).
- **iOS Delegate Retention**: Maintained strong Compose state references to `UIDocumentPickerDelegateProtocol` in multiplatform-showcase to prevent UIKit weak delegate deallocation during presentation.

## [0.0.10] - 2026-09-24

### Added
- **Compose Multiplatform Matrix**: Added support and CI verification for Compose Multiplatform `1.10`, `1.11`, and `1.12`.
- **iOS Keyboard Control**: Added `hideKeyboard()` command to `E2ETestScope` for programmatic software keyboard dismissal on iOS.
- **Android 17 Compatibility**: Upgraded `androidx.test.espresso` to `3.7.0` for compatibility with Android 17 / SDK 36.

### Fixed & Resolved Issues
- **Selector Resolution Priority**: Prioritized container nodes over leaf text nodes during ambiguous selector resolution to resolve outer interactive components reliably.
- **iOS Runloop Latency & Teardown**: Extracted semantics lookup out of EDT dispatch loops to reduce runloop latency and prevented host process exit on socket disconnects.
- **Wasm Browser Download Redundancy**: Prevented Playwright from re-downloading browser binaries when already installed in the local cache.
- **Leaf Semantics Isolation**: Scoped text extraction in Wasm to interactive nodes to avoid leaking irrelevant container texts.

### CI & Tooling
- **Windows CI Verification**: Added CI test pipelines on Windows runners for Desktop (JVM) and Web (WasmJs) targets.
- Upgraded Gradle wrapper to `9.3.1` across the repository and samples for Android Gradle Plugin (AGP) `9.1.0` compatibility.
## [0.0.9] - 2026-08-28

### Added
- **Video Recording Flags**: Added `--video`, `--granularity`, `--post-roll-ms`, and `--step-delay-ms` options on `e2eTest`, and `video` task prefix for all target-specific runs (`./gradlew video e2eAndroidTest`, `e2eIosTest`, `e2eDesktopTest`, `e2eWasmTest`).
- **Host Test Classpath Resolver**: Extracted `HostTestClasspathResolver` to uniformly discover host test classpaths and compilation tasks across KMP and Android application modules.
- **Standalone Android Guide**: Added guide for integrating Parikshan into standalone Jetpack Compose Android applications.

### Fixed & Resolved Issues
- **Standalone Android Dependencies**: Fixed dependency resolution for published Maven artifacts in standalone Android projects without the KMP plugin.
- **Test Task Isolation**: Isolated Parikshan E2E scenarios from standard Android unit test tasks (`testDebugUnitTest`).
- **Target Video Propagation**: Fixed missing video recording flag propagation on `e2eAndroidTest` and `e2eIosTest` tasks.
- **Wasm Expression-Body Support**: Auto-initialized JS bridge hooks inside `ParikshanComposeViewport` to support single-expression `fun main() = ComposeViewport(...)` entry points.
- **API Visibility**: Scoped internal video recorder classes to `internal`.

### CI & Documentation
- Split GitHub Pages workflow into separate build and deploy jobs.
- Automated tag-based Dokka API reference and Wasm demo builds in `deploy-docs.yml`.

## [0.0.8] - 2026-08-20

### Added
- **Window Layout & Sizing**: Added runtime window positioning and sizing options (`--layout=side-by-side`, `--window-size=<w>x<h>`, `--desktop-window-size`, `--wasm-window-size`, `--app-mode`).
- **Synchronized Multi-Target Execution**: Added lockstep step-barrier test execution (`--sync`) driving multiple target platforms concurrently.
- **Continuous Watch Mode & Keep-Alive**: Added file system watcher (`--watch`) for automatic re-execution on code changes, and persistent application session preservation (`--keep-alive`).
- **Documentation Verification**: Added `scripts/verify-docs-local.sh` script automating MkDocs, Dokka API reference, and showcase Wasm distribution builds.

### Fixed & Resolved Issues
- **Issue #10**: Fixed iOS text input focus and crash issues on un-tagged input fields by adding parent label text fallback and KVC input safety.
- **Issue #12**: Resolved plugin configuration failures on mobile-only KMP projects lacking explicit Desktop/JVM targets.
- **Issue #13**: Added safe host test task resolution for `com.android.kotlin.multiplatform.library` modules without throwing `UnknownTaskException`.
- **Issue #15**: Refactored test tasks and target configurers to use Gradle `TaskProvider` APIs for full Gradle Configuration Cache compatibility.
- **Issue #16**: Prevented false-positive test passes by ignoring `e2eTest` blocks during standard host unit test tasks (e.g., `testAndroidHostTest`) and activating them strictly during Parikshan E2E tasks.

### Changes
- Improved documentation and website layout

## [0.0.6] - 2026-07-24

### Added
- Added support for all Compose Multiplatform project layouts, including standalone applications, multi-module split projects (`:composeApp`, `:androidApp`, `:iosApp`), and `:shared` module architectures.
- Added automatic target application discovery across Android, iOS, Desktop, and Wasm multi-module project structures.
- Added `cmp-latest` full-stack storefront sample to demonstrate real-world testing workflows including server mocking, database seeding, and end-to-end integration.
- Added `composables-sample` to demonstrate and verify Parikshan against custom design systems and non-Material UI primitives (e.g., `composeunstyled`).
- Extracted Gradle plugin tasks into dedicated `DefaultTask` classes with full Gradle Configuration Cache compatibility (`--configuration-cache`).
- Added dynamic port forwarding and configurable port properties (`parikshan.port`, `parikshan.android.port`, `parikshan.ios.port`) with automatic collision resolution.
- Integrated Kover code coverage tracking for JVM unit test suites with HTML and XML report generation.
- Added automatic `JAVA_HOME` and `PATH` propagation across child processes (`xcodebuild`, `jlink`, `am instrument`).

### Changed
- Updated iOS instrumentation engine to support Compose Multiplatform 1.11.0+ while maintaining full backward compatibility with Compose Multiplatform 1.10.1.
- Replaced per-class process spawning with batch suite execution to reduce multi-target test runtimes.
- Suppressed internal client, server, and driver modules from generated Dokka documentation to surface a clean public API.
- Sanitized environment variable propagation (`SDKROOT`, `ARCHS`, `PLATFORM_NAME`) when executing `xcodebuild` from Gradle.

### Fixed
- Fixed Wasm asset serving by adding missing MIME types (`.css`, `.png`, `.json`) to the local embedded test server.
- Added HTTP readiness polling (`postPing`) and automated `logcat` error dumping on Android instrumentation startup.
- Fixed optional activity launcher argument handling (`am instrument`) when `launcherActivity` is omitted or empty.


## [0.0.5] - 2026-07-15

### Changed
- Docs & Demo updated


## [0.0.4] - 2026-07-15

### Fixed
- resolved publishing pipeline for Gradle Plugin Portal and Maven Central

## [0.0.3] - 2026-07-14

### Added
- Added iOS ComposeScene remote E2E driver, zero-config standalone Android E2E support, and improved gestures (dragging/swiping) for Wasm and Desktop.
- Added parallel multi-target test execution (`e2eTest`), unified multi-platform HTML reporting, and automated video recording configuration.
- Added video file links in reports

### Fixed
- Fixed Wasm tag-stripping issues, overlay scrolling bugs on iOS, and AWT focus stealing during background tests.
- Fixed a polymorphic JSON serialization exception in `ProtocolSerializationTest` and resolved port conflicts during parallel execution.
- Removed legacy setup template scripts and consolidated the documentation website layout.


## [0.0.2] - 2026-06-02

### Fixed
- Fixed issues related to CI failure in macOS release artifact in release workflow
- Restored missing GitHub Pages deployment logic in the release workflow

### Changed
- Improved documentation

## [0.0.1] - 2026-06-02

### Added
- Initial release of Parikshan.
- Cross-platform intent-based DSL (`click`, `input`, `assertVisible`, `assertText`).
- Smart Selector engine with tag, text, and substring resolution.
- Multiplatform drivers for Android, iOS, Desktop (JVM), and Web (Wasm).
- In-app orchestration server for Compose Multiplatform.
- Parikshan Gradle Plugin for automated environment setup and execution.
- Headless CI support via XVFB and Playwright integration.
- Video recording out-of-the-box with `CLASS` and `SESSION` strategy configuration.
