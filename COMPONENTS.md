# Component review for 2.3.0-rc.1

This candidate is for evaluation. Keep current app pins. The packaged stable
repository still contains 2.2.0. This report covers the supported Kotlin
surface, excluding implementation details under vendor.

**Stable** means reviewed for the stated use. **Experimental** means test in a
fixture and check the real host before adopting. **Incomplete** means keep an
existing solution. Unlisted components have no approval. A successful build
does not establish visual parity.

## Reference and scope

The source review used HyperLPA at be3674b, including its application-level
wrappers, and the Miuix example and library at 5c732e11. The demo links the
published 0.9.5-rc06 artifacts. Local changes in a reference app's Miuix fork
are outside this candidate. The checks below describe test coverage and gaps.
A physical device comparison remains open.

| Component | Status | Reference behavior and remaining checks |
| --- | --- | --- |
| HyperNavigation, HyperDestination | Experimental | The Miuix example and HyperLPA use horizontal paging with a spring and gesture arbitration. Exercise reversing a tap, swiping both ways, state retention and the rail breakpoint. Check a live finger interrupting a fling, RTL and wide screens. |
| HyperOverlayViewport, LocalHyperOverlayBackdrop | Experimental | Like HyperLPA's finished page, captures bars and content without the popup host. Check live scrolling behind glass, nested hosts, fallback color and disabled blur. |
| HyperDialog, HyperItemDialog, HyperDialogAction, HyperDialogActions | Experimental | Miuix root popup with retained title, record and adaptive action width. Check translated labels, destructive roles and dismissal under changing data. |
| HyperTextInputDialog, rememberHyperDialogFocusRequester | Experimental | Mirrors the separation of visual eligibility and submission in InputDialog. Test validation, double submission, cancellation and interrupted reopen. Check frame spacing with real keyboards and hardware Back before replacing an app editor. |
| HyperSheetLayout, HyperBottomSheet, HyperItemBottomSheet, safeSheetHeaderTitle | Experimental | The sheet owns its scroll in the simple case. Custom headers use an explicit scroll slot. Check drag dismissal, long titles and live glass under both themes. |
| HyperSearchOverlay, HyperSettingsSearch, HyperSetting, searchSettings, rememberHyperSettingHighlight, hyperSettingHighlight | Experimental | Miuix search overlay with insets, multi-term search and destination highlighting. Check localized matching and navigation to a result across screens. |
| HyperTopBar, animateHyperScrollBy, LocalHyperBackdrop, HyperTopBarIconButton, HyperBackButton, HyperSearchButton, HyperInfoButton, HyperShareButton | Experimental | Scroll-aware title and page-only capture. Check compact actions, translated titles, status bar insets and tap-to-top after a programmatic scroll. |
| HyperAboutScreen | Incomplete | Measured header with custom art slot and title transition. HyperLPA's artwork, collapse and short-scroll behavior still need comparison at the same offsets. |
| HyperTheme, HyperMode, HyperAccent, HyperAppearance, HyperAppearanceStore, HyperAppearanceScreen, HyperAppearanceLabels | Experimental | Miuix palette, blur and scale controls with an optional app store. Test serialization, invalid values and scale changes. Check activity recreation, system palette changes, large fonts and dropdown backdrops. |
| HyperOnboarding, HyperSetupStep, HyperSetupStyle, HyperOnboardingHost | Experimental | Circular welcome expansion, reversible focus transitions and return to the retained home screen. Uses original artwork. Check interrupted Back, short heights, reduced motion and first-run timing. Consent and persistence belong to the app. |
| HyperWorkflowActions, HyperAction | Experimental | Floating actions follow the reference's adaptive clearance and busy state. Check shadows through translucent surfaces, disabled and busy labels, keyboard insets and repeated taps. |
| HyperSubmitButton, HyperDateStrip | Experimental | Miuix submission control with a fixed label slot and horizontal date selection. Check long localized labels, scrolling to a changed selection and midnight rollover. |
| HyperPageStateHost, HyperPageStateKind, HyperPageStateFadeInMillis, HyperPageStateFadeOutMillis, hyperPageStateTransition, HyperLoadingState, HyperEmptyState, HyperEmptyStateSpec, HyperEmptyStateActionButton, HyperErrorState | Experimental | See the catalog's feedback examples and the light and dark control references. Check retry during exit and announcements with accessibility services. |
| LocalHyperBlurEnabled, HyperNavTransition, HyperFormStep | Experimental | Miuix route transition and in-place steps are distinct. Check predictive Back and outgoing fields, focus and actions during interrupted steps. |
| WithoutTextMotion, BlurMotionText, PreferenceExpansion, preferenceExpansionLayer, ExpansionHeightSpring, HyperDisclosureChevron | Experimental | Compare the preference wrappers in HyperLPA. Check fast value changes, expansion reversal and disabled blur. |
| RevealList, rememberRevealList, rememberRowReorder, revealingPreferenceGroup | Experimental | Keyed insertion, removal and reorder. Membership and reorder have unit coverage. Compare neighboring bounds during a scrolled list mutation. |
| MutationVisibility, MutationContent, MutationEnterMillis, MutationExitMillis, PreferenceValueExpansion, InlineMetadata, HyperMetadataRow, HyperChipRow | Experimental | Retain outgoing values during layout changes. Check rapid reversals, empty metadata, chip overflow and immediate redaction with app data. |
| HyperModuleStatusCard, HyperModuleTone | Experimental | Optional independent preview. HyperLPA has no equivalent module manager. Check long status messages, contrast and the actual module host. |
| HyperMemoryCache, HyperImageCache, rememberHyperRemoteImage | Incomplete | Session storage and thumbnail helpers have no visual parity target. Memory clearing has unit coverage. Review host policy, cache boundaries, download limits and invalidation before adopting remote images. |
| HyperLintRegistry, HyperUiDetector, HyperManifestAndCopyDetector | Experimental | Test custom checks against real manifests and Kotlin call sites. Lint cannot judge animation or materials. |
| assertNoOverlapWith, assertHorizontalRowSpaced, assertSingleLineLabel | Stable | Test-only Compose assertions. Use alongside screenshots and motion checks. They have no runtime UI behavior. |

## Evidence for this candidate

The API 35 emulator run passed all 14 instrumentation tests at 1080 × 2400,
420 dpi and default system font scale. The tests use synthetic data. The
controls also have light and dark reference images at fixed densities.

- Pager checks sampled the horizontal offset during a reversal, then exercised
  swipes, accessibility paging, a distant tab and retention across a rail change.
- A pixel inside the dialog changed with the captured red and blue backgrounds
  when blur was on and remained identical when it was off.
- Checks covered reopening after 48 ms, validation, retained label and enabled
  state 64 ms into dismissal, a rejected second submission and keyboard
  ownership after focus changes. The ownership test uses a test controller.
- Setup checks reversed the welcome transition, used both reminder choices,
  went back and finished. Diagnostic frames were reviewed for the welcome
  expansion, controls, dialog exit, appearance, About and the opaque fallback.
- Thirteen JVM tests passed across core, motion, screens and Lint. Six installer
  tests passed against the bundled stable repository. Both Maven manifests
  verified all five modules.

These checks do not measure frame pacing with a physical display or real IME.
The release build still needs a side-by-side device check. No visual component
has been promoted to Stable by this run.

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
