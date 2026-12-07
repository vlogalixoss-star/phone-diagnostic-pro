package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.ads.AdManager
import com.example.data.model.formatByteSize
import com.example.ui.navigation.SpeedCleanRoute
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.FileManagerScreen
import com.example.ui.screens.JunkCleanerScreen
import com.example.ui.screens.PhoneBoosterScreen
import com.example.ui.screens.PrivacyPolicyScreen
import com.example.ui.screens.SecurityScannerScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StorageAnalyzerScreen
import com.example.ui.screens.VideoCleanerScreen
import com.example.ui.viewmodel.FileManagerViewModel
import com.example.ui.viewmodel.MainScannerViewModel
import kotlinx.coroutines.launch

private data class BottomNavTab(
    val route: SpeedCleanRoute,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val TopLevelTabs = listOf(
    BottomNavTab(
        SpeedCleanRoute.Dashboard,
        R.string.nav_dashboard,
        Icons.Filled.Home,
        Icons.Outlined.Home,
        "nav_tab_dashboard"
    ),
    BottomNavTab(
        SpeedCleanRoute.JunkCleaner,
        R.string.nav_cleaner,
        Icons.Filled.CleaningServices,
        Icons.Outlined.CleaningServices,
        "nav_tab_cleaner"
    ),
    BottomNavTab(
        SpeedCleanRoute.SecurityScanner,
        R.string.nav_security,
        Icons.Filled.Security,
        Icons.Outlined.Security,
        "nav_tab_security"
    ),
    BottomNavTab(
        SpeedCleanRoute.StorageAnalyzer,
        R.string.nav_storage,
        Icons.Filled.PieChart,
        Icons.Outlined.PieChart,
        "nav_tab_storage"
    ),
    BottomNavTab(
        SpeedCleanRoute.FileManager,
        R.string.nav_files,
        Icons.Filled.FolderOpen,
        Icons.Outlined.FolderOpen,
        "nav_tab_files"
    )
)

@Composable
fun SpeedCleanApp(
    mainViewModel: MainScannerViewModel,
    fileManagerViewModel: FileManagerViewModel,
    adManager: AdManager
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current

    val uiState by mainViewModel.uiState.collectAsStateWithLifecycle()
    val fileUiState by fileManagerViewModel.uiState.collectAsStateWithLifecycle()
    val authorizedFolders by mainViewModel.authorizedFolders.collectAsStateWithLifecycle()
    val lastCleanup by mainViewModel.lastCleanup.collectAsStateWithLifecycle()
    val lastSecurityScan by mainViewModel.lastSecurityScan.collectAsStateWithLifecycle()
    val historyList by mainViewModel.historyList.collectAsStateWithLifecycle()
    val themeMode by mainViewModel.themeMode.collectAsStateWithLifecycle()
    val languageCode by mainViewModel.languageCode.collectAsStateWithLifecycle()
    val adConsentMode by mainViewModel.adConsentMode.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.uiMessageEvent) {
        when (uiState.uiMessageEvent) {
            "saf_access_error" -> {
                snackbarHostState.showSnackbar(context.getString(R.string.saf_access_error))
                mainViewModel.clearUiMessage()
            }
            "scan_error" -> {
                snackbarHostState.showSnackbar(context.getString(R.string.scan_error))
                mainViewModel.clearUiMessage()
            }
        }
    }

    val isSettingsOrPrivacy = currentDestination?.hasRoute<SpeedCleanRoute.Settings>() == true ||
        currentDestination?.hasRoute<SpeedCleanRoute.PrivacyPolicy>() == true

    fun navigateTopLevel(route: SpeedCleanRoute) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 720.dp && !isSettingsOrPrivacy

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail && !isSettingsOrPrivacy) {
                    NavigationBar(modifier = Modifier.navigationBarsPadding()) {
                        TopLevelTabs.forEach { tab ->
                            val selected = currentDestination?.hasRoute(tab.route::class) == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopLevel(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag(tab.testTag)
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
                if (useRail) {
                    NavigationRail {
                        TopLevelTabs.forEach { tab ->
                            val selected = currentDestination?.hasRoute(tab.route::class) == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    NavHost(
                        navController = navController,
                        startDestination = SpeedCleanRoute.Dashboard
                    ) {
                        composable<SpeedCleanRoute.Dashboard> {
                            DashboardScreen(
                                uiState = uiState,
                                lastCleanup = lastCleanup,
                                lastSecurityScan = lastSecurityScan,
                                adManager = adManager,
                                adConsentMode = adConsentMode,
                                hasAuthorizedFolders = authorizedFolders.isNotEmpty(),
                                onAuthorizeFolder = { mainViewModel.authorizeSafFolder(it) },
                                onRunFullScan = { mainViewModel.runComprehensiveScan() },
                                onNavigate = { route ->
                                    if (TopLevelTabs.any { it.route == route }) {
                                        navigateTopLevel(route)
                                    } else {
                                        navController.navigate(route)
                                    }
                                }
                            )
                        }

                        composable<SpeedCleanRoute.JunkCleaner> {
                            JunkCleanerScreen(
                                uiState = uiState,
                                authorizedFolders = authorizedFolders,
                                adManager = adManager,
                                adConsentMode = adConsentMode,
                                onAuthorizeFolder = { mainViewModel.authorizeSafFolder(it) },
                                onScanJunk = { mainViewModel.scanJunk() },
                                onToggleItem = { mainViewModel.toggleJunkSelection(it) },
                                onSelectCategory = { cat, sel -> mainViewModel.selectAllJunkInCategory(cat, sel) },
                                onCleanSelected = { act -> mainViewModel.cleanSelectedJunk(act) }
                            )
                        }

                        composable<SpeedCleanRoute.VideoCleaner> {
                            VideoCleanerScreen(
                                uiState = uiState,
                                authorizedFolders = authorizedFolders,
                                adManager = adManager,
                                adConsentMode = adConsentMode,
                                onAuthorizeFolder = { mainViewModel.authorizeSafFolder(it) },
                                onScanVideos = { uris -> mainViewModel.scanVideos(uris) },
                                onToggleVideo = { mainViewModel.toggleVideoSelection(it) },
                                onCleanVideos = { act -> mainViewModel.cleanSelectedVideos(act) }
                            )
                        }

                        composable<SpeedCleanRoute.PhoneBooster> {
                            PhoneBoosterScreen(
                                uiState = uiState,
                                adManager = adManager,
                                adConsentMode = adConsentMode,
                                onOptimizeAppBuffers = { mainViewModel.optimizeAppBuffers() },
                                onOpenAppsSettings = { mainViewModel.openSystemAppsSettings() },
                                onOpenStorageSettings = { mainViewModel.openSystemStorageSettings() }
                            )
                        }

                        composable<SpeedCleanRoute.SecurityScanner> {
                            SecurityScannerScreen(
                                uiState = uiState,
                                authorizedFolders = authorizedFolders,
                                adManager = adManager,
                                adConsentMode = adConsentMode,
                                onAuthorizeFolder = { mainViewModel.authorizeSafFolder(it) },
                                onScanFolders = { mainViewModel.scanSecurityFolders() },
                                onInspectFiles = { uris -> mainViewModel.inspectPickedFilesForSecurity(uris) },
                                onDeleteFinding = { finding -> mainViewModel.deleteSecurityFinding(finding) }
                            )
                        }

                        composable<SpeedCleanRoute.StorageAnalyzer> {
                            StorageAnalyzerScreen(
                                uiState = uiState,
                                authorizedFolders = authorizedFolders,
                                adManager = adManager,
                                adConsentMode = adConsentMode,
                                onAuthorizeFolder = { mainViewModel.authorizeSafFolder(it) },
                                onAnalyzeStorage = { mainViewModel.analyzeStorageCategories() },
                                onOpenFile = { file ->
                                    if (!mainViewModel.openManagedFile(file)) {
                                        coroutineScope.launch {
                                            snackbarHostState.showSnackbar(context.getString(R.string.files_open_error))
                                        }
                                    }
                                },
                                onDeleteFile = { file -> mainViewModel.deleteManagedFile(file) }
                            )
                        }

                        composable<SpeedCleanRoute.FileManager> {
                            FileManagerScreen(
                                uiState = fileUiState,
                                authorizedFolders = authorizedFolders,
                                onAuthorizeFolder = { mainViewModel.authorizeSafFolder(it) },
                                onOpenLocalRoot = { title -> fileManagerViewModel.openLocalRoot(title) },
                                onOpenAuthorizedRoot = { folder -> fileManagerViewModel.openAuthorizedRoot(folder) },
                                onOpenDirectory = { dir -> fileManagerViewModel.openDirectory(dir) },
                                onOpenFile = { file ->
                                    if (!fileManagerViewModel.openFile(file)) {
                                        coroutineScope.launch {
                                            snackbarHostState.showSnackbar(context.getString(R.string.files_open_error))
                                        }
                                    }
                                },
                                onNavigateBreadcrumb = { idx -> fileManagerViewModel.navigateToBreadcrumb(idx) },
                                onSearchChange = { q -> fileManagerViewModel.setSearchQuery(q) },
                                onSortChange = { field -> fileManagerViewModel.setSort(field) },
                                onToggleSelect = { id -> fileManagerViewModel.toggleSelection(id) },
                                onSelectAll = { fileManagerViewModel.selectAllVisible() },
                                onClearSelection = { fileManagerViewModel.clearSelection() },
                                onDeleteSelected = {
                                    fileManagerViewModel.deleteSelected { deleted, bytes ->
                                        mainViewModel.refreshDeviceMetrics()
                                        mainViewModel.analyzeStorageCategories()
                                        coroutineScope.launch {
                                            snackbarHostState.showSnackbar(
                                                context.getString(
                                                    R.string.deleted_result_msg,
                                                    deleted,
                                                    formatByteSize(bytes)
                                                )
                                            )
                                        }
                                    }
                                }
                            )
                        }

                        composable<SpeedCleanRoute.Settings> {
                            SettingsScreen(
                                themeMode = themeMode,
                                languageCode = languageCode,
                                adConsentMode = adConsentMode,
                                authorizedFolders = authorizedFolders,
                                historyList = historyList,
                                adManager = adManager,
                                onSetTheme = { mainViewModel.setThemeMode(it) },
                                onSetLanguage = { mainViewModel.setLanguageCode(it) },
                                onSetAdConsent = { mainViewModel.setAdConsentMode(it) },
                                onRevokeFolder = { mainViewModel.revokeSafFolder(it) },
                                onClearHistory = { mainViewModel.clearHistory() },
                                onOpenPrivacyPolicy = { navController.navigate(SpeedCleanRoute.PrivacyPolicy) },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<SpeedCleanRoute.PrivacyPolicy> {
                            PrivacyPolicyScreen(onBack = { navController.popBackStack() })
                        }
                    }
                }
            }
        }
    }
}
