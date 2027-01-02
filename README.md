# HyperKit

HyperKit provides reusable dialogs, sheets, top bars, motion and layout tests for
Android apps built with Jetpack Compose and [Miuix](https://github.com/compose-miuix-ui/miuix).
The bundled stable release is 2.4.0 with patched Miuix 0.9.5-rc08.1
(based on upstream v0.9.5-rc08) and Compose 1.13.0. Read the [component review](COMPONENTS.md)
before choosing a component. Existing apps can keep their current versions.

## Add HyperKit to an app

For a standard Android Compose app with a single `app` module and Kotlin Gradle
scripts, preview the changes and then apply them from a stable release checkout.
Published Miuix Blur 0.9.5-rc08 requires Android 13 (API 33) or newer.

```sh
python3 scripts/sync.py /path/to/android-app --screens
python3 scripts/sync.py /path/to/android-app --screens --apply
```

Omit `--screens` for a core-only integration. The command verifies the package,
preserves existing optional dependencies, updates supported Gradle version pins
and SHA-256 verification entries, and bundles the notices and Maven artifacts.
The installer declines unknown pins, modified local packages and downgrades.
Review the changes and commit the generated `ui-packages/` with the app.
Versions stay pinned until the next explicit synchronization.

For custom layouts, use `scripts/install.py` to copy the release and register
the repository, then align Gradle and any dependency verification metadata.
An example with all the optional libraries follows.

```kotlin
dependencies {
    implementation("dev.hyperkit:hyperos-ui-core:2.4.0")
    implementation("dev.hyperkit:hyperos-ui-screens:2.4.0")
    implementation("dev.hyperkit:hyperos-ui-mod:2.4.0")
    androidTestImplementation("dev.hyperkit:hyperos-ui-test:2.4.0")
}
```

## Screens and demo

Run `./gradlew :demo:assembleDebug` or open the demo module in Android Studio.
The [catalog](demo/src/main/kotlin/dev/hyperkit/demo/MainActivity.kt) exercises
the components with local sample data. It never requests real permissions.

- Use `HyperTextInputDialog` from core for a single editable field. Supply
  localized labels, optional filtering, sync and suspending validation, and a
  host callback for saving. Set a stable session key when editing records.
  Keep a Miuix Scaffold around overlays and use `adjustResize`.
  For glass, wrap the finished page inside the outer Scaffold content slot
  with `HyperOverlayViewport`. Keep the popup host outside this capture.
  The dialog and bottom sheet use this backdrop when no page backdrop is
  supplied. With blur disabled the viewport skips capture.
- Import `dev.hyperkit.screens.*` for the optional screens. `HyperTheme` and
  `HyperAppearanceScreen` share an immutable `HyperAppearance`. Use the app's
  existing preference store or load `HyperAppearanceStore.read()` once and
  persist changes with `write()`. Text scaling preserves Android font scale.
  Supply translated `HyperAppearanceLabels` for localized UI.
- `HyperNavigation` uses stable destination IDs, a bottom bar on compact
  screens and a rail from 600 dp. Apply the selection callback synchronously.
  Taps target a page immediately and swipes commit at rest. Reserve the supplied clearance below lists.
  Record only the scrolling content for top bars. Never sample a backdrop
  inside the layer being recorded.
- `HyperAboutScreen` accepts custom artwork, a mark, version, links and extra
  content. The header follows the measured hero during scrolling.
- `HyperOnboarding` presents setup steps and optional secondary actions.
  Use `HyperOnboardingHost` around the home screen for an animated handoff.
  Pass a step and `HyperSetupStyle.Welcome`, `Form` or `Ready`, then pass a
  null step to return. Keep a distinct stable ID for each step.
  The app owns permission contracts, Back handling and completion state.
  Use `HyperWorkflowActions` for a floating primary action with an optional
  secondary choice. Place it outside its page capture.
- `HyperSettingsSearch` matches titles, sections and aliases. Navigate to the
  selected setting, pass its current list index to `rememberHyperSettingHighlight`
  and apply `Modifier.hyperSettingHighlight` to the matching row.

## Tests

`ParityTest` covers mid-flight tab changes, swipe selection, retained editor
actions and setup interruption. The optional instrumentation argument
`inspectFrames=true` saves diagnostic frames of synthetic screens in the
debug app's private files directory.

Run `python3 scripts/test_sync.py` after packing. Run the demo's Android tests
on an isolated API 35 emulator with the default Android fonts and English locale.
`./gradlew :demo:connectedDebugAndroidTest` runs interaction and screenshot
checks when only that emulator is connected. The controls use fixed density,
light and dark palettes, and two font scales. A change above 12 levels per
channel on more than 0.5% of pixels fails the comparison. Other API levels
still run the layout and behavior assertions.

To update references intentionally, run the tests with
`-Pandroid.testInstrumentationRunnerArguments.recordGoldens=true`. Review
`files/controls-Light.png` and `files/controls-Dark.png` in the debug app's
private storage, copy accepted images to `demo/src/androidTest/assets/` and
rerun without the flag. Never regenerate references during comparisons.

## Modules

| Module | Artifact | Purpose |
| --- | --- | --- |
| `:hyperos-ui-motion` | `dev.hyperkit:hyperos-ui-motion` | `LocalHyperBlurEnabled`, `BlurMotionText`, `WithoutTextMotion`, `PreferenceExpansion`, `RevealList` / `rememberRevealList` (required `ready`), `HyperDisclosureChevron`, `HyperNavTransition` |
| `:hyperos-ui-core` | `dev.hyperkit:hyperos-ui-core` | `HyperTextInputDialog`, `HyperTopBar` (8 dp action spacing), `HyperDialog` / `HyperItemDialog`, `HyperBottomSheet` / `HyperItemBottomSheet` (safe header capping + progressive blur), `HyperSearchOverlay`, `HyperSubmitButton`, `HyperDateStrip`, `HyperLoadingState` / `HyperEmptyState` / `HyperErrorState`, `HyperMemoryCache`, `HyperImageCache` + bundled `lint.jar` |
| `:hyperos-ui-screens` | `dev.hyperkit:hyperos-ui-screens` | Optional appearance, theme, navigation, search, workflow buttons, onboarding and About |
| `:hyperos-ui-mod` | `dev.hyperkit:hyperos-ui-mod` | Optional `HyperModuleStatusCard` for LSPosed/Xposed settings apps |
| `:hyperos-ui-lint` | bundled via `lintPublish` | Custom Android Lint checks (`HyperRawOverlayUsage`, `HyperDisabledColorOverride`, `HyperPrefsInComposition`, `HyperMissingAdjustResize`, `HyperMiddleDotCopy`) |
| `:hyperos-ui-test` | `dev.hyperkit:hyperos-ui-test` | Compose UI layout assertions (`assertNoOverlapWith`, `assertHorizontalRowSpaced`) |

Pass the page's `LazyListState` to `HyperTopBar` and keep the Miuix nested scroll
connection on the list. The bar also follows programmatic jumps and
restored positions. For forward jumps from an expanded title, use
`listState.animateHyperScrollBy(scrollBehavior, distancePx)` to fold the title
and scroll the content in one animation.

Use `HyperDialogActions` for paired Cancel and Confirm buttons. Pass short
localized verbs and keep the object in the dialog title. At large font scales
the pair can stack to preserve full-size labels. Test each action with
`assertSingleLineLabel()` on its unmerged text node.

Hosts that already resolve text styles can use
`BlurMotionText(text, modifier, textAlign, render)` to animate their original
renderer. Pass a direct label renderer such as Compose BasicText to avoid
re-entering a host text interceptor.

## Animate in-place changes

The motion APIs are included with `hyperos-ui-core`. Choose the smallest layout
that owns the changing space. Use `PreferenceValueExpansion(value)` for an
optional row and `InlineMetadata(value)` for one horizontal slot. Pass null to
collapse it and include conditional padding inside the content. Use
`MutationContent(state, contentKey = { ... })` when switching layouts and
`MutationVisibility` for a short fade with optional vertical resizing.

Use `HyperMetadataRow` to coordinate two optional slots. It handles the first
arrival and last departure together, keeps populated slots mounted and
animates the gap. The trailing slot measures first. `HyperChipRow` handles
keyed chips and overflow. Supply the labels and controls from the app.

```kotlin
@Composable
fun Summary(labels: List<String>, date: String?) {
    HyperMetadataRow(
        leading = labels.takeIf { it.isNotEmpty() },
        trailing = date,
        topPadding = 6.dp,
        leadingContent = { items, hasDate ->
            HyperChipRow(
                items = items,
                limit = if (hasDate) 1 else 2,
                keyOf = { it }, // Labels in this example are unique and stable.
                overflow = { count -> Text("+$count") },
                chip = { label -> Text(label, maxLines = 1) },
            )
        },
        trailingContent = { text -> Text(text, maxLines = 1) },
    )
}
```

Gate clicks on current state while departing content is still drawn. Apply
privacy changes immediately. Check the position of the next row halfway
through opening, closing and reversing the transition with blur on and off.

For lazy lists, pass a keyed `rememberRevealList` to
`LazyListScope.revealingPreferenceGroup` with the parent list state and a
unique group name. Pass `reorder = rememberRowReorder(keys)` for sortable
groups, computing it in composition before building the lazy list. Insertions
and removals already move the rows below them through the reveal.

## Build, test, and pack a release

```bash
python3 scripts/pack_release.py
```

This runs detector and library unit tests, builds Maven artifacts including
source archives and writes a SHA-256 manifest. Stable versions go to
`artifacts/release/`. Prereleases go to `build/preview/` so the installers
continue to read the stable package.

Before publishing, set `PRIVATE_TERMS` locally to one sensitive term per line
and run `python3 scripts/check_public.py`. It checks tracked files, nested
archives, the Git index and reachable history. Keep the term list out of Git.

## Text input and overlays

Use `rememberHyperDialogFocusRequester(show)` inside `HyperDialog` and attach
its result to the first text field with `Modifier.focusRequester(requester)`.
Let the focused dialog dismiss the keyboard. Clearing focus before the exit
can reset the editor configuration during a quick reopen.
Set `android:windowSoftInputMode="adjustResize"` on the host activity.

Use `HyperSheetLayout` when the caller supplies a custom scroll container,
header actions or backdrop. Use `HyperBottomSheet` for ordinary lists.

## Account and form navigation

Open a distinct task from an arrow row with a typed Miuix route. For stages
of one task use `HyperFormStep(step) { stage, active -> ... }` from the motion
module. Branch on the supplied stage, disable outgoing inputs and actions
with `active`, and keep drafts and timers out of the stage key. Use
`PreferenceExpansion` for dependent controls that stay on the same screen.
Use `HyperDialogActions(confirmRole = GlassDialogButtonRole.Destructive, ...)`
for destructive confirmations with adaptive sizing.

## License

HyperKit is available under the [Apache License 2.0](LICENSE). See [NOTICE](NOTICE)
for attribution. Dependencies retain their respective licenses.
