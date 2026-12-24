# HyperKit

HyperKit provides reusable dialogs, sheets, top bars, motion and layout tests for
Android apps built with Jetpack Compose and [Miuix](https://github.com/compose-miuix-ui/miuix).
Version 2.1.0 uses Miuix 0.9.5-rc06 and Compose 1.13.0.

## Add HyperKit to an app

From this checkout, run the installer against an Android project that uses
Kotlin Gradle scripts.

```sh
python3 scripts/install.py /path/to/android-app
```

The installer verifies the packaged release and registers a local Maven
repository in `settings.gradle.kts`. Commit the generated `ui-packages/`
directory with your app so contributors and CI can build independently.
Add the dependencies you need to the app module.

```kotlin
dependencies {
    implementation("dev.hyperkit:hyperos-ui-core:2.1.0")
    androidTestImplementation("dev.hyperkit:hyperos-ui-test:2.1.0")
}
```

The installer replaces the packaged HyperKit version. Update the matching
Gradle versions and dependency verification hashes when upgrading.

## Modules

| Module | Artifact | Purpose |
| --- | --- | --- |
| `:hyperos-ui-motion` | `dev.hyperkit:hyperos-ui-motion` | `LocalHyperBlurEnabled`, `BlurMotionText`, `WithoutTextMotion`, `PreferenceExpansion`, `RevealList` / `rememberRevealList` (required `ready`), `HyperDisclosureChevron`, `HyperNavTransition` |
| `:hyperos-ui-core` | `dev.hyperkit:hyperos-ui-core` | `HyperTopBar` (8 dp action spacing), `HyperDialog` / `HyperItemDialog`, `HyperBottomSheet` / `HyperItemBottomSheet` (safe header capping + progressive blur), `HyperSearchOverlay`, `HyperSubmitButton`, `HyperDateStrip`, `HyperLoadingState` / `HyperEmptyState` / `HyperErrorState`, `HyperMemoryCache`, `HyperImageCache` + bundled `lint.jar` |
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

This runs the Lint detector test suite and library unit tests, publishes all release AARs and sources JARs into `artifacts/release/maven/`, and writes a SHA-256 verified `artifacts/release/release.json`.

Before publishing, set `PRIVATE_TERMS` locally to one sensitive term per line
and run `python3 scripts/check_public.py`. It checks tracked files, nested
archives, the Git index and reachable history. Keep the term list out of Git.

## Text input and overlays

Use `rememberHyperDialogFocusRequester(show)` inside `HyperDialog` and attach
its result to the first text field with `Modifier.focusRequester(requester)`.
Let Miuix dismiss the keyboard so a quick reopen keeps the editor configuration.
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
