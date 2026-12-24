package dev.hyperkit.demo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.hyperkit.mod.*
import dev.hyperkit.motion.*
import dev.hyperkit.screens.*
import dev.hyperkit.ui.*
import java.time.LocalDate
import top.yukonga.miuix.kmp.basic.*
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.*
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val store = remember { HyperAppearanceStore(applicationContext) }
            var appearance by remember { mutableStateOf<HyperAppearance?>(null) }
            LaunchedEffect(store) { appearance = store.read() }
            appearance?.let { current ->
                HyperTheme(current) {
                    Scaffold { _ ->
                        Gallery(current) { appearance = it; store.write(it) }
                    }
                }
            }
        }
    }
}

@Composable
internal fun Mark() {
    val color = MiuixTheme.colorScheme.primary
    Canvas(Modifier.size(88.dp)) {
        drawRoundRect(Brush.linearGradient(listOf(color, Color(0xFF5052DB))), cornerRadius = CornerRadius(size.width * .29f))
        listOf(.28f, .57f).forEach { x ->
            drawRoundRect(Color.White, Offset(size.width * x, size.height * .23f),
                Size(size.width * .15f, size.height * .54f), CornerRadius(size.width * .08f))
        }
        drawRect(Color.White, Offset(size.width * .38f, size.height * .435f), Size(size.width * .24f, size.height * .13f))
    }
}

private val examples = listOf(
    HyperSetting("editor", "Text input", "Dialogs", listOf("keyboard", "validation")),
    HyperSetting("sheet", "Bottom sheet", "Overlays"),
    HyperSetting("setup", "Onboarding", "Workflow buttons", listOf("permission", "welcome")),
    HyperSetting("motion", "Animated rows", "Motion", listOf("chips", "expand")),
    HyperSetting("dates", "Date strip", "Controls"),
    HyperSetting("submit", "Submit button", "Controls", listOf("busy")),
    HyperSetting("states", "Page states", "Feedback", listOf("loading", "empty", "error")),
    HyperSetting("module", "Module status", "Optional components"),
)

@Composable
internal fun Gallery(appearance: HyperAppearance, update: (HyperAppearance) -> Unit) {
    val tabs = remember {
        listOf(
            HyperDestination("catalog", GlassNavigationItem(MiuixIcons.Symbol.ListView.toImageVector(), "Catalog")),
            HyperDestination("appearance", GlassNavigationItem(MiuixIcons.Symbol.Settings.toImageVector(), "Appearance")),
            HyperDestination("about", GlassNavigationItem(MiuixIcons.Symbol.Info.toImageVector(), "About")),
        )
    }
    var tab by rememberSaveable { mutableStateOf("catalog") }
    var setup by rememberSaveable { mutableIntStateOf(-1) }
    BackHandler(setup >= 0 || tab != "catalog") { if (setup >= 0) setup-- else tab = "catalog" }
    Box(Modifier.fillMaxSize()) {
        HyperNavigation(tabs, tab, { tab = it },
            modifier = if (setup >= 0) Modifier.clearAndSetSemantics {} else Modifier,
        ) { page, clearance ->
            when (page) {
                "catalog" -> Catalog(clearance) { setup = 0 }
                "appearance" -> Column(Modifier.fillMaxSize()) {
                    HyperTopBar("Appearance", MiuixScrollBehavior(), false, wide = true)
                    HyperAppearanceScreen(appearance, update, padding = PaddingValues(
                        start = 16.dp, end = 16.dp, top = 8.dp, bottom = clearance + 48.dp,
                    ))
                }
                "about" -> {
                    val uri = LocalUriHandler.current
                    HyperAboutScreen(
                        "HyperKit", "Android component library", { Mark() },
                        listOf(
                            HyperAction("Source code") { uri.openUri("https://github.com/FreeTeaspoon/HyperKit") },
                            HyperAction("Apache License 2.0") { uri.openUri("https://www.apache.org/licenses/LICENSE-2.0") },
                        ), bottomClearance = clearance,
                    )
                }
            }
        }
        if (setup >= 0) {
            val welcome = HyperSetupStep(
                "welcome", "Welcome", "Explore a sample setup. No device permissions will be requested.",
                HyperAction("Continue") { setup = 1 }, illustration = { Mark() },
            )
            val permission = HyperSetupStep(
                "permission", "Reminders", "An app can explain a permission here before asking Android.",
                HyperAction("Try reminder preview") { setup = 2 }, HyperAction("Skip") { setup = 2 },
                illustration = { Mark() },
            )
            val ready = HyperSetupStep(
                "ready", "All set", "Your preview is complete.", HyperAction("Done") { setup = -1 },
                illustration = { Mark() },
            )
            HyperOnboarding(listOf(welcome, permission, ready)[setup], onBack = { setup-- })
        }
    }
}

@Composable
private fun Catalog(clearance: Dp, setup: () -> Unit) {
    var editing by remember { mutableStateOf(false) }
    var sheet by remember { mutableStateOf(false) }
    var searching by remember { mutableStateOf(false) }
    var target by remember { mutableStateOf<String?>(null) }
    var name by rememberSaveable { mutableStateOf("Sample") }
    var expanded by rememberSaveable { mutableStateOf(false) }
    var day by rememberSaveable { mutableIntStateOf(0) }
    var state by rememberSaveable { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(busy) { if (busy) { kotlinx.coroutines.delay(1600); busy = false } }
    val list = rememberLazyListState()
    val scroll = MiuixScrollBehavior()
    val page = if (LocalHyperBlurEnabled.current) rememberLayerBackdrop(backgroundColor = MiuixTheme.colorScheme.surface) else null
    val highlight = rememberHyperSettingHighlight(target, examples.indexOfFirst { it.id == target }, list) { target = null }
    Scaffold(
        topBar = {
            HyperTopBar("HyperKit", list, scroll, backdrop = page, actions = {
                HyperSearchButton({ searching = true })
                HyperInfoButton({ sheet = true })
            })
        },
    ) { insets ->
        LazyColumn(
            Modifier.fillMaxSize().nestedScroll(scroll.nestedScrollConnection)
                .then(if (page == null) Modifier else Modifier.layerBackdrop(page)),
            state = list,
            contentPadding = PaddingValues(
                top = insets.calculateTopPadding() + 8.dp, start = 16.dp, end = 16.dp,
                bottom = clearance + insets.calculateBottomPadding() + 20.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(examples, key = { it.id }) { example ->
                Card {
                    Column(Modifier.fillMaxWidth().hyperSettingHighlight(highlight == example.id)) {
                        when (example.id) {
                            "editor" -> ArrowPreference(example.title, summary = name, onClick = { editing = true })
                            "sheet" -> ArrowPreference(example.title, onClick = { sheet = true })
                            "setup" -> ArrowPreference(example.title, onClick = setup)
                            "motion" -> {
                                BasicComponent(
                                    title = example.title, onClick = { expanded = !expanded },
                                    endActions = { HyperDisclosureChevron(expanded) },
                                )
                                PreferenceExpansion(expanded) {
                                    Row(Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp)) {
                                        HyperChipRow(listOf("Amber", "Jade", "Ocean", "Sky"), 3, { it },
                                            overflow = { Text("+$it") }) {
                                            Text(it, Modifier.background(MiuixTheme.colorScheme.surface, RoundedCornerShape(18.dp))
                                                .padding(horizontal = 9.dp, vertical = 5.dp))
                                        }
                                    }
                                }
                            }
                            "dates" -> {
                                BasicComponent(title = example.title)
                                HyperDateStrip(remember { List(10) { LocalDate.now().plusDays(it.toLong()) } }, day, { day = it },
                                    modifier = Modifier.padding(bottom = 12.dp))
                            }
                            "submit" -> HyperSubmitButton("Try submission", { busy = true }, Modifier.fillMaxWidth().padding(16.dp), busy = busy)
                            "states" -> {
                                BasicComponent(title = example.title, onClick = { state = (state + 1) % 3 },
                                    endActions = { BlurMotionText(listOf("Empty", "Loading", "Error")[state]) })
                                when (state) {
                                    0 -> HyperEmptyState("No entries")
                                    1 -> HyperLoadingState("Loading entries")
                                    else -> HyperErrorState("Unable to load", actionText = "Retry", onAction = { state = 0 })
                                }
                            }
                            "module" -> HyperModuleStatusCard(
                                "Sample module", "Enabled", "Preview", HyperModuleTone.Success,
                                rememberVectorPainter(MiuixIcons.Symbol.Info.toImageVector()), { sheet = true },
                            )
                        }
                    }
                }
            }
        }
    }
    HyperSettingsSearch(searching, examples, "Find a component", "No matches", { searching = false }) { target = it.id }
    HyperTextInputDialog(
        editing, "Display name", name, "Cancel", "Save", { editing = false }, { name = it; editing = false },
        maxLength = 32, validate = { if (it.trim().length < 2) "Use at least two characters" else null },
    )
    HyperBottomSheet(sheet, "HyperKit", { sheet = false }, backdrop = page) {
        Text("Explore the controls, change the appearance or preview a setup flow. All sample data stays on this device.",
            modifier = Modifier.padding(20.dp))
    }
}
