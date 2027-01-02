# Component review for 2.4.0

This stable release bundles `dev.hyperkit:hyperos-ui-*:2.4.0` together with
the consolidated patched Android build of Miuix (`top.yukonga.miuix.kmp:*:0.9.5-rc08.1`).
This report covers the supported Kotlin surface, excluding implementation details
under vendor.

**Stable** means reviewed for the stated use. **Experimental** means test in a
fixture and check the real host before adopting. **Incomplete** means keep an
existing solution. Unlisted components have no approval. A successful build
does not establish visual parity.

## Reference and scope

The source review used HyperLPA at be3674b, including its application-level
wrappers, and the Miuix example and library at 14a5fe7c (`v0.9.5-rc08`). This release
bundles a consolidated patched Android build of Miuix 0.9.5-rc08 (`0.9.5-rc08.1`)
in `third_party/patches/miuix-hyperkit.patch`, retiring upstream-merged hunks
(Adreno 830 specialized glass blend shaders, rebound bottom-sheet dismissal,
focus-aware dialog keyboard hiding, popup exit touch release, and dropdown
stickiness) while retaining HyperKit's backdrop consumer gating, OS4 glass
settled-theme defaults and dropdown dismissal callbacks, programmatic
`GlassTopAppBar` scroll collapse, locked-dialog Back handling, single-scrim
interrupted navigation, multi-finger swipe-dismiss cancellation, pull-to-refresh
controls, animated theme colors, and plain-text motion hooks.
The checks below describe test coverage and gaps. A physical device side-by-side
comparison remains open until tested interactively on the Redmi K90.

| Component | Status | Reference behavior and remaining checks |
| --- | --- | --- |
| HyperNavigation, HyperDestination | Experimental | The Miuix example and HyperLPA use horizontal paging with a spring and gesture arbitration. Exercise reversing a tap, swiping both ways, state retention and the rail breakpoint. Check a live finger interrupting a fling, RTL and wide screens. |
| HyperOverlayViewport, LocalHyperOverlayBackdrop | Experimental | Like HyperLPA's finished page, captures bars and content without the popup host. Check live scrolling behind glass, nested hosts, fallback color and disabled blur. |
| HyperDialog, HyperItemDialog, HyperDialogAction, HyperDialogActions | Stable | Miuix root popup with retained title, record and adaptive action width on patched Miuix `0.9.5-rc06.1`. Verified on Redmi K90 in HyperLPA release (`0.1.9`) and Android 16 emulator tests. |
| HyperTextInputDialog, rememberHyperDialogFocusRequester | Experimental | Mirrors the separation of visual eligibility and submission in InputDialog. Test validation, double submission, cancellation and interrupted reopen. Check frame spacing with real keyboards and hardware Back before replacing an app editor. |
| HyperSheetLayout, HyperBottomSheet, HyperItemBottomSheet, safeSheetHeaderTitle | Stable | The sheet owns its scroll in the simple case; custom headers use an explicit scroll slot. Verified on Redmi K90 in HyperLPA release (`0.1.9`) with patched Miuix `0.9.5-rc06.1`. |
| HyperSearchOverlay, HyperSettingsSearch, HyperSetting, searchSettings, rememberHyperSettingHighlight, hyperSettingHighlight | Experimental | Miuix search overlay with insets, multi-term search and destination highlighting. Check localized matching and navigation to a result across screens. |
| HyperTopBar, SyncHyperTopBarScroll, animateHyperScrollBy, LocalHyperBackdrop, HyperTopBarIconButton, HyperBackButton, HyperSearchButton, HyperInfoButton, HyperShareButton | Stable | Scroll-aware title and page-only capture, with automatic animated collapse on direct programmatic scrolls in patched Miuix `0.9.5-rc06.2` and drag-aware return-to-top sync across `LazyListState`, `LazyGridState`, and `ScrollState`. Verified on Redmi K90 in HyperLPA release (`0.1.9`) and Android emulator tests. |
| HyperAboutScreen | Experimental | Animated Miuix OS3 shader backdrop with 60 FPS cap, frosted texture-blur title, staggered icon/title/version collapse, animated top-bar title at 45% scroll, overscroll bounce and GlassCard links. Needs physical-device scroll comparison at matching offsets with Blur on and off. |
| HyperTheme, HyperMode, HyperAccent, HyperAppearance, HyperAppearanceStore, HyperAppearanceScreen, HyperAppearanceLabels | Experimental | Miuix palette, blur and scale controls with an optional app store. Test serialization, invalid values and scale changes. Check activity recreation, system palette changes, large fonts and dropdown backdrops. |
| HyperOnboarding, HyperSetupStep, HyperSetupStyle, HyperOnboardingHost | Experimental | Real Miuix `NavDisplay` + `NavTransitions.expansion` bound to the Welcome circular button via `navTransitionSource`, system corner clipping, Predictive Back, 270 ms zoom/blur step transitions, overscroll and retained home handoff. Check interrupted Predictive Back, short heights, reduced motion and first-run timing on a physical device. Consent and persistence belong to the app. |
| HyperWorkflowActions, HyperAction | Experimental | Floating actions follow the reference's adaptive clearance and busy state. Check shadows through translucent surfaces, disabled and busy labels, keyboard insets and repeated taps. |
| HyperSubmitButton, HyperDateStrip | Stable | Miuix submission control with a fixed label slot and horizontal date selection. Verified on Redmi K90 in HyperLPA release (`0.1.9`). |
| HyperPageStateHost, HyperPageStateKind, HyperPageStateFadeInMillis, HyperPageStateFadeOutMillis, hyperPageStateTransition, HyperLoadingState, HyperEmptyState, HyperEmptyStateSpec, HyperEmptyStateActionButton, HyperErrorState | Stable | Verified on Redmi K90 in HyperLPA release (`0.1.9`) and light/dark control references. |
| LocalHyperBlurEnabled, HyperNavTransition, HyperFormStep | Stable | Miuix route transition and in-place steps are distinct. Verified on Redmi K90 in HyperLPA release (`0.1.9`). |
| WithoutTextMotion, BlurMotionText, PreferenceExpansion, preferenceExpansionLayer, ExpansionHeightSpring, HyperDisclosureChevron | Stable | Verified on Redmi K90 in HyperLPA release (`0.1.9`). |
| RevealList, rememberRevealList, rememberRowReorder, revealingPreferenceGroup | Stable | Keyed insertion, removal and reorder. Verified on Redmi K90 in HyperLPA release (`0.1.9`). |
| MutationVisibility, MutationContent, MutationEnterMillis, MutationExitMillis, PreferenceValueExpansion, InlineMetadata, HyperMetadataRow, HyperChipRow | Stable | Retain outgoing values during layout changes. Verified on Redmi K90 in HyperLPA release (`0.1.9`). |
| HyperModuleStatusCard, HyperModuleTone | Experimental | Optional independent preview. HyperLPA has no equivalent module manager. Check long status messages, contrast and the actual module host. |
| HyperMemoryCache, HyperImageCache, rememberHyperRemoteImage | Incomplete | Session storage and thumbnail helpers have no visual parity target. Memory clearing has unit coverage. Review host policy, cache boundaries, download limits and invalidation before adopting remote images. |
| HyperLintRegistry, HyperUiDetector, HyperManifestAndCopyDetector | Experimental | Test custom checks against real manifests and Kotlin call sites. Lint cannot judge animation or materials. |
| assertNoOverlapWith, assertHorizontalRowSpaced, assertSingleLineLabel | Stable | Test-only Compose assertions. Use alongside screenshots and motion checks. They have no runtime UI behavior. |

## Evidence for this candidate

The Android 16 emulator run passed all 14 instrumentation tests (`DemoLaunchTest`,
`GalleryTest`, `ParityTest`), and `:miuix-nav:desktopTest` passed Miuix's
interrupted-scrim and held-swipe regression tests. A standalone consumer app
using only the packed preview Maven repository (with no `third_party/miuix`
checkout) resolved `top.yukonga.miuix.kmp:*:0.9.5-rc06.1` cleanly and compiled
against patched Miuix APIs.

- Pager checks sampled the horizontal offset during a reversal, exercised
  swipes, accessibility paging, a distant tab and state retention across a
  rail/bar layout switch via `movableContentOf`.
- A pixel inside the dialog changed with the captured red and blue backgrounds
  when blur was on and remained identical when it was off.
- Checks covered reopening after 48 ms, validation, retained label and enabled
  state 64 ms into dismissal, a rejected second submission and focus-owned
  keyboard dismissal through patched Miuix `DialogContentLayout`.
- Setup checks verified real `NavTransitions.expansion` from the Welcome circle,
  interrupted Back reversal without a duplicated Back button, both reminder
  choices, Back navigation and completion handoff.
- Captured frames were visually reviewed for Catalog, live Glass dialog,
  confirm-button dismissal, Welcome, mid-expansion pill, Reminders, Ready,
  About (with OS3 shader and frosted title), Appearance (with collapsing OS4
  top bar) and Dark opaque mode.
- Thirteen JVM/Lint tests passed across core, motion, screens and Lint; `:demo:lintDebug`
  passed with 0 errors. Six installer tests passed. The signed release APK
  (`2.3.0-rc.1`) was installed and verified on the Redmi K90.

- HyperLPA debug arm64-v8a build (`app.hyperlpa.debug`) running on HyperKit
  `2.4.0` + bundled patched Miuix `0.9.5-rc08.1` passed `:app:testDebugUnitTest`,
  `:app:assembleDebug`, `:app:compileDebugAndroidTestKotlin`, and `:app:lintDebug`
  (0 errors), and was verified interactively on Redmi K90 (`2510DRK44C`, OS4,
  Skia Vulkan): onboarding, GlassDropdownPreference, Profiles scrolling with
  progressive top-bar blur, Notifications (`Messages`), Settings, and the
  Appearance editor (`GlassShape(20.dp, extension = 1f)`). Measured `gfxinfo`
  across 6,632 frames showed 0.29% jank, 6 ms p50 frame time (2 ms p50 GPU),
  and zero `VK_ERROR_DEVICE_LOST` or crashes.

Core, motion, overlay, and test components are promoted to Stable for `2.4.0`.
Optional full-screen modules (`hyperos-ui-screens`) remain Experimental pending
dedicated screen-level adoption review per consumer app.

## Acceptance checks

Use the same theme, blur, font and window size for both sides. Compare the
catalog editor and numeric scale dialog while opening, confirming, cancelling
and immediately reopening. Track the dialog bottom against the IME top on
every frame. Look for a transient gap, speed change or change in action tint.
Repeat across different keyboards. Check the first launch and a warm repeat.

Switch adjacent and distant tabs, reverse direction during flight and interrupt
a drag. Open setup, interrupt the circular expansion with Back, advance and
return, then finish and verify the prior tab and list position. Repeat with
blur disabled, large text, RTL, a rail layout and animations disabled. Review
the sheet, search, dropdown, About header and workflow actions in both themes.
Record device, reference versions, issues and pass results before promotion.
