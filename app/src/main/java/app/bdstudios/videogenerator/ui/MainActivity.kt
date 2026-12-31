package app.bdstudios.videogenerator.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import app.bdstudios.videogenerator.BdApp
import app.bdstudios.videogenerator.R
import app.bdstudios.videogenerator.ui.screens.ApiManagerScreen
import app.bdstudios.videogenerator.ui.screens.ExplorerScreen
import app.bdstudios.videogenerator.ui.screens.GeneratorScreen
import app.bdstudios.videogenerator.ui.screens.HistoryScreen
import app.bdstudios.videogenerator.ui.screens.PromptScreen
import app.bdstudios.videogenerator.ui.screens.RefsScreen
import app.bdstudios.videogenerator.ui.Drafts
import app.bdstudios.videogenerator.ui.screens.HomeScreen
import app.bdstudios.videogenerator.ui.screens.SettingsScreen
import app.bdstudios.videogenerator.ui.theme.BdTheme
import app.bdstudios.videogenerator.ui.theme.bd

class MainActivity : ComponentActivity() {
    private var openHistory by mutableStateOf(false)

    private val notifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        openHistory = intent?.data?.host == "history"
        if (Build.VERSION.SDK_INT >= 33) notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        val app = application as BdApp
        setContent {
            val mode by app.settings.theme.collectAsStateWithLifecycle()
            BdTheme(mode) { BdNavHost(app, openHistory = openHistory) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.data?.host == "history") openHistory = true
    }
}

private data class Tab(val route: String, val label: Int, val icon: ImageVector)

private val tabs = listOf(
    Tab("home", R.string.nav_home, Icons.Filled.Home),
    Tab("generate", R.string.nav_generate, Icons.Filled.Movie),
    Tab("explorer", R.string.nav_explorer, Icons.Filled.Widgets),
    Tab("api", R.string.nav_api, Icons.Filled.Cloud),
    Tab("history", R.string.nav_history, Icons.Filled.History),
)

@Composable
fun BdNavHost(app: BdApp, openHistory: Boolean) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val current = backStack?.destination?.route
    if (openHistory && current == "home") {
        androidx.compose.runtime.LaunchedEffect(Unit) { nav.navigate("history") { launchSingleTop = true } }
    }
    Scaffold(
        containerColor = bd.page,
        bottomBar = {
            if (tabs.any { it.route == current }) {
                NavigationBar(containerColor = bd.panel, tonalElevation = androidx.compose.ui.unit.Dp.Unspecified) {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = current == tab.route,
                            onClick = {
                                if (current != tab.route) {
                                    nav.navigate(tab.route) {
                                        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = null) },
                            label = { Text(stringResource(tab.label), style = MaterialTheme.typography.labelSmall) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = bd.onAccent,
                                selectedTextColor = bd.fg,
                                indicatorColor = bd.accent,
                                unselectedIconColor = bd.fgDim,
                                unselectedTextColor = bd.fgDim,
                            ),
                        )
                    }
                }
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding)) {
            NavHost(navController = nav, startDestination = "home") {
                composable("home") {
                    HomeScreen(
                        app = app,
                        onGenerate = { nav.navigate("generate") { launchSingleTop = true } },
                        onConnect = { nav.navigate("api") { launchSingleTop = true } },
                        onSettings = { nav.navigate("settings") },
                        onHistory = { nav.navigate("history") { launchSingleTop = true } },
                        onRefs = { nav.navigate("refs") { launchSingleTop = true } },
                    )
                }
                composable(
                    "generate?model={model}&provider={provider}&r={r}",
                    arguments = listOf(navArgument("model") { type = NavType.StringType; defaultValue = "" }, navArgument("provider") { type = NavType.StringType; defaultValue = "" }, navArgument("r") { type = NavType.StringType; defaultValue = "" }),
                ) { entry ->
                    GeneratorScreen(
                        app = app,
                        initialModel = entry.arguments?.getString("model").orEmpty(),
                        initialProvider = entry.arguments?.getString("provider").orEmpty(),
                        onOpenApi = { nav.navigate("api") { launchSingleTop = true } },
                        onOpenHistory = { nav.navigate("history") { launchSingleTop = true } },
                        initialNonce = entry.arguments?.getString("r").orEmpty(),
                        onOpenPrompt = { text -> Drafts.prompt = text; nav.navigate("prompt") { launchSingleTop = true } },
                        onOpenHistoryRefs = { nav.navigate("refs") { launchSingleTop = true } },
                    )
                }
                composable("explorer") {
                    ExplorerScreen(
                        app = app,
                        onUseForVideo = { providerId, modelId ->
                            nav.navigate("generate?model=${java.net.URLEncoder.encode(modelId, "UTF-8")}&provider=$providerId") { launchSingleTop = true }
                        },
                    )
                }
                composable("api") { ApiManagerScreen(app) }
                composable("refs") {
                    RefsScreen(app, onBack = { nav.popBackStack() }, onUse = { nav.navigate("generate?r=${System.nanoTime()}") { launchSingleTop = true } })
                }
                composable("prompt") {
                    PromptScreen(Drafts.prompt.orEmpty(), onBack = { nav.popBackStack() })
                }
                composable("history") {
                    HistoryScreen(
                        app,
                        onOpenApi = { nav.navigate("api") { launchSingleTop = true } },
                        onRegenerate = { regen ->
                            Drafts.regen = regen
                            val m = java.net.URLEncoder.encode(regen.modelId, "UTF-8")
                            nav.navigate("generate?model=$m&provider=${regen.providerId}&r=${System.nanoTime()}") { launchSingleTop = true }
                        },
                    )
                }
                composable("settings") { SettingsScreen(app, onBack = { nav.popBackStack() }, onOpenApi = { nav.navigate("api") { launchSingleTop = true } }) }
            }
        }
    }
}

