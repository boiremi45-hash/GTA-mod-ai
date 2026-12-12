package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ui.SaModViewModel
import com.example.ui.screens.AiForgeScreen
import com.example.ui.screens.BackupVaultScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ModDetailScreen
import com.example.ui.screens.ScannerPatcherScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.SaModStudioTheme
import kotlinx.coroutines.launch

private const val ROUTE_DASHBOARD = "dashboard"
private const val ROUTE_FORGE = "forge"
private const val ROUTE_SCANNER = "scanner"
private const val ROUTE_BACKUPS = "backups"
private const val ROUTE_SETTINGS = "settings"
private const val ROUTE_MOD_DETAIL = "mod_detail/{modId}"

private data class TopNavItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val TOP_NAV_ITEMS = listOf(
    TopNavItem(
        route = ROUTE_DASHBOARD,
        label = "Vault",
        selectedIcon = Icons.Filled.Dashboard,
        unselectedIcon = Icons.Outlined.Dashboard,
        testTag = "nav_dashboard"
    ),
    TopNavItem(
        route = ROUTE_FORGE,
        label = "AI Forge",
        selectedIcon = Icons.Filled.AutoAwesome,
        unselectedIcon = Icons.Outlined.AutoAwesome,
        testTag = "nav_forge"
    ),
    TopNavItem(
        route = ROUTE_SCANNER,
        label = "Patcher",
        selectedIcon = Icons.Filled.FolderOpen,
        unselectedIcon = Icons.Outlined.FolderOpen,
        testTag = "nav_scanner"
    ),
    TopNavItem(
        route = ROUTE_BACKUPS,
        label = "Backups",
        selectedIcon = Icons.Filled.Shield,
        unselectedIcon = Icons.Outlined.Shield,
        testTag = "nav_backups"
    ),
    TopNavItem(
        route = ROUTE_SETTINGS,
        label = "Settings",
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_settings"
    )
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SaModStudioTheme {
                SaModStudioApp()
            }
        }
    }
}

@Composable
fun SaModStudioApp(viewModel: SaModViewModel = viewModel()) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val mods by viewModel.mods.collectAsStateWithLifecycle()
    val backups by viewModel.backups.collectAsStateWithLifecycle()
    val logs by viewModel.patchLogs.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val forgeState by viewModel.forgeState.collectAsStateWithLifecycle()
    val scannerState by viewModel.scannerState.collectAsStateWithLifecycle()
    val isPatching by viewModel.isPatching.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val isTopLevelRoute = TOP_NAV_ITEMS.any { it.route == currentRoute }

    val navigateToTopLevel: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 720.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (isTopLevelRoute && !useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        TOP_NAV_ITEMS.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTopLevel(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label) },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isTopLevelRoute && useRail) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        TOP_NAV_ITEMS.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTopLevel(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label) },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_DASHBOARD,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(ROUTE_DASHBOARD) {
                        DashboardScreen(
                            mods = mods,
                            backups = backups,
                            preferences = preferences,
                            isPatching = isPatching,
                            onOpenForge = { navigateToTopLevel(ROUTE_FORGE) },
                            onOpenScanner = { navigateToTopLevel(ROUTE_SCANNER) },
                            onModClick = { modId -> navController.navigate("mod_detail/$modId") },
                            onPatchMod = { mod ->
                                if (preferences.gameTreeUri == null) {
                                    navigateToTopLevel(ROUTE_SCANNER)
                                }
                                viewModel.patchModToDevice(mod)
                            },
                            onRollbackMod = { modId -> viewModel.rollbackMod(modId) },
                            onDeleteMod = { mod -> viewModel.deleteMod(mod) }
                        )
                    }

                    composable(ROUTE_FORGE) {
                        AiForgeScreen(
                            forgeState = forgeState,
                            isPatching = isPatching,
                            onGenerateSkin = viewModel::generateSkinMod,
                            onGenerateVehicle = viewModel::generateVehicleMod,
                            onGenerateScript = viewModel::generateCleoScript,
                            onPatchGeneratedMod = { mod ->
                                if (preferences.gameTreeUri == null) {
                                    navigateToTopLevel(ROUTE_SCANNER)
                                }
                                viewModel.patchModToDevice(mod)
                            },
                            onInspectGeneratedMod = { modId ->
                                navController.navigate("mod_detail/$modId")
                            },
                            onResetForge = viewModel::resetForge
                        )
                    }

                    composable(ROUTE_SCANNER) {
                        ScannerPatcherScreen(
                            scannerState = scannerState,
                            preferences = preferences,
                            mods = mods,
                            isPatching = isPatching,
                            onDirectoryPicked = viewModel::onGameDirectorySelected,
                            onRescan = viewModel::rescanConnectedDirectory,
                            onInitializeStageLayout = viewModel::initializeModStageLayout,
                            onSnapshotConfigs = viewModel::createManualSnapshot,
                            onPatchMod = viewModel::patchModToDevice
                        )
                    }

                    composable(ROUTE_BACKUPS) {
                        BackupVaultScreen(
                            backups = backups,
                            logs = logs,
                            preferences = preferences,
                            isPatching = isPatching,
                            onToggleAutoBackup = viewModel::setAutoBackup,
                            onVerifyBackup = viewModel::verifyBackup,
                            onRestoreBackup = viewModel::restoreBackup
                        )
                    }

                    composable(ROUTE_SETTINGS) {
                        SettingsScreen()
                    }

                    composable(
                        route = ROUTE_MOD_DETAIL,
                        arguments = listOf(navArgument("modId") { type = NavType.StringType })
                    ) { backStackEntry ->
                        val modId = backStackEntry.arguments?.getString("modId").orEmpty()
                        val mod by viewModel.observeMod(modId).collectAsStateWithLifecycle(initialValue = null)
                        ModDetailScreen(
                            mod = mod,
                            hasBackup = backups.any { it.modId == modId },
                            isPatching = isPatching,
                            onBack = { navController.popBackStack() },
                            onPatchMod = { target ->
                                if (preferences.gameTreeUri == null) {
                                    navigateToTopLevel(ROUTE_SCANNER)
                                }
                                viewModel.patchModToDevice(target)
                            },
                            onRollbackMod = viewModel::rollbackMod,
                            onDeleteMod = viewModel::deleteMod,
                            onCopiedMessage = { msg ->
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            }
                        )
                    }
                }
            }
        }
    }
}
