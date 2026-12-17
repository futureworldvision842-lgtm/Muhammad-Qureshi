package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.domain.model.GaigsRoute
import com.example.domain.model.GaigsScope
import com.example.ui.components.*
import com.example.ui.screens.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.GaigsUiState
import com.example.ui.viewmodel.GaigsViewModel
import kotlinx.coroutines.launch

private data class NavEntry(
    val route: GaigsRoute,
    val label: String,
    val icon: ImageVector,
    val section: String
)

private val gaigsNavEntries = listOf(
    NavEntry(GaigsRoute.Overview, "Overview", Icons.Default.Dashboard, "Core"),
    NavEntry(GaigsRoute.Feed, "Action Feed", Icons.Default.DynamicFeed, "Core"),
    NavEntry(GaigsRoute.Governance, "Governance", Icons.Default.HowToVote, "Core"),
    NavEntry(GaigsRoute.Projects, "Projects", Icons.Default.Construction, "Core"),
    NavEntry(GaigsRoute.Treasury, "Wallet & Ledger", Icons.Default.AccountBalanceWallet, "Core"),
    NavEntry(GaigsRoute.Services, "Work & Skills", Icons.Default.WorkOutline, "Core"),
    NavEntry(GaigsRoute.Communities, "Communities", Icons.Default.Groups, "Civic"),
    NavEntry(GaigsRoute.CommunityAdmin, "Society Admin", Icons.Default.AdminPanelSettings, "Civic"),
    NavEntry(GaigsRoute.Constitution, "Constitution", Icons.Default.Gavel, "Civic"),
    NavEntry(GaigsRoute.Messages, "Messages", Icons.Default.Forum, "Civic"),
    NavEntry(GaigsRoute.Map, "Action Map", Icons.Default.Map, "Civic"),
    NavEntry(GaigsRoute.JarvisHub, "Personal JARVIS", Icons.Default.SmartToy, "Intelligence"),
    NavEntry(GaigsRoute.MissionDesk, "Mission Desk", Icons.Default.Public, "Intelligence"),
    NavEntry(GaigsRoute.Library, "MQ Library", Icons.Default.LibraryBooks, "Intelligence"),
    NavEntry(GaigsRoute.VideoFeed, "Video Feed", Icons.Default.PlayCircleOutline, "Intelligence"),
    NavEntry(GaigsRoute.Emergency, "Emergency", Icons.Default.WarningAmber, "Operations"),
    NavEntry(GaigsRoute.News, "Civic News", Icons.Default.Newspaper, "Operations"),
    NavEntry(GaigsRoute.Companies, "Organizations", Icons.Default.Business, "Operations"),
    NavEntry(GaigsRoute.HumanityLab, "Humanity Lab", Icons.Default.Science, "Operations"),
    NavEntry(GaigsRoute.Crew, "Founding Crew", Icons.Default.VolunteerActivism, "Operations"),
    NavEntry(GaigsRoute.Operations, "Roles & Ops", Icons.Default.VerifiedUser, "Operations"),
    NavEntry(GaigsRoute.Dao, "Civic DAO", Icons.Default.AccountTree, "Operations"),
    NavEntry(GaigsRoute.GlobalPulse, "Global Pulse", Icons.Default.Language, "Operations"),
    NavEntry(GaigsRoute.Profile, "Profile", Icons.Default.Person, "Account"),
    NavEntry(GaigsRoute.Settings, "Settings", Icons.Default.Settings, "Account")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GaigsApp(
    widthSizeClass: WindowWidthSizeClass,
    viewModel: GaigsViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    if (uiState.isLoading) {
        Box(
            modifier = Modifier.fillMaxSize().background(GaigsBg),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = GaigsCyan)
        }
        return
    }

    if (uiState.persisted.user == null) {
        AuthScreen(uiState = uiState, viewModel = viewModel)
        return
    }

    BackHandler(enabled = uiState.currentRoute != GaigsRoute.Overview) {
        viewModel.navigateBack()
    }

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var showJarvisSheet by remember { mutableStateOf(false) }
    var showNotifications by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.toastMessage) {
        val msg = uiState.toastMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearToast()
    }

    val useRail = widthSizeClass != WindowWidthSizeClass.Compact
    val unreadNotifs = uiState.persisted.notifications.count { it.unread }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = GaigsPanel,
                drawerContentColor = GaigsText,
                modifier = Modifier.widthIn(max = 310.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = stringResource(id = R.string.app_name),
                        style = MaterialTheme.typography.headlineSmall,
                        color = GaigsCyan,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                    Text(
                        text = uiState.persisted.user?.name.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = GaigsMuted,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                    HorizontalDivider(color = GaigsLine, modifier = Modifier.padding(vertical = 8.dp))

                    val sections = gaigsNavEntries.groupBy { it.section }
                    sections.forEach { (sec, entries) ->
                        Text(
                            text = sec.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = GaigsMuted,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                        entries.forEach { entry ->
                            NavigationDrawerItem(
                                selected = uiState.currentRoute == entry.route,
                                onClick = {
                                    viewModel.navigate(entry.route)
                                    coroutineScope.launch { drawerState.close() }
                                },
                                icon = { Icon(entry.icon, contentDescription = null) },
                                label = { Text(entry.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                colors = NavigationDrawerItemDefaults.colors(
                                    selectedContainerColor = GaigsCyanContainer,
                                    selectedIconColor = GaigsCyan,
                                    selectedTextColor = GaigsText,
                                    unselectedIconColor = GaigsMuted,
                                    unselectedTextColor = GaigsText
                                ),
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }
            }
        }
    ) {
        Scaffold(
            containerColor = GaigsBg,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(GaigsPanel)
                        .windowInsetsPadding(WindowInsets.statusBars)
                ) {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = GaigsPanel,
                            titleContentColor = GaigsText
                        ),
                        navigationIcon = {
                            IconButton(
                                onClick = { coroutineScope.launch { drawerState.open() } },
                                modifier = Modifier.testTag("topbar_menu_btn")
                            ) {
                                Icon(Icons.Default.Menu, contentDescription = stringResource(id = R.string.cd_open_drawer), tint = GaigsText)
                            }
                        },
                        title = {
                            Text(
                                text = gaigsNavEntries.firstOrNull { it.route == uiState.currentRoute }?.label ?: "GAIGS",
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        actions = {
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = GaigsGoldContainer,
                                border = BorderStroke(1.dp, GaigsGold.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable { viewModel.navigate(GaigsRoute.Treasury) }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = "${uiState.persisted.wallet.available} GCR",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = GaigsGold
                                )
                            }
                            IconButton(onClick = { showNotifications = true }) {
                                BadgedBox(badge = { if (unreadNotifs > 0) Badge { Text("$unreadNotifs") } }) {
                                    Icon(Icons.Default.Notifications, contentDescription = stringResource(id = R.string.cd_notifications), tint = GaigsText)
                                }
                            }
                            IconButton(onClick = { viewModel.navigate(GaigsRoute.Profile) }) {
                                Icon(Icons.Default.AccountCircle, contentDescription = stringResource(id = R.string.cd_profile), tint = GaigsCyan)
                            }
                        }
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val activeScope = GaigsScope.fromKey(uiState.persisted.scope)
                        GaigsScope.entries.forEach { sc ->
                            FilterChip(
                                selected = activeScope == sc,
                                onClick = { viewModel.setScope(sc) },
                                label = { Text(sc.label) },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("scope_${sc.key}")
                            )
                        }
                    }
                    HorizontalDivider(color = GaigsLine)
                }
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = GaigsPanel,
                        contentColor = GaigsText,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        val primaryTabs = listOf(
                            Triple(GaigsRoute.Overview, "Home", Icons.Default.Dashboard),
                            Triple(GaigsRoute.Feed, "Feed", Icons.Default.DynamicFeed),
                            Triple(GaigsRoute.Governance, "Decide", Icons.Default.HowToVote),
                            Triple(GaigsRoute.Communities, "Societies", Icons.Default.Groups),
                            Triple(GaigsRoute.JarvisHub, "JARVIS", Icons.Default.SmartToy)
                        )
                        primaryTabs.forEach { (route, title, icon) ->
                            NavigationBarItem(
                                selected = uiState.currentRoute == route,
                                onClick = { viewModel.navigate(route) },
                                icon = { Icon(icon, contentDescription = null) },
                                label = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = GaigsCyan,
                                    selectedTextColor = GaigsCyan,
                                    indicatorColor = GaigsCyanContainer,
                                    unselectedIconColor = GaigsMuted,
                                    unselectedTextColor = GaigsMuted
                                )
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                FloatingActionButton(
                    onClick = { showJarvisSheet = true },
                    containerColor = GaigsCyan,
                    contentColor = GaigsBg,
                    modifier = Modifier.testTag("jarvis_fab")
                ) {
                    Icon(Icons.Default.SmartToy, contentDescription = stringResource(id = R.string.cd_jarvis_fab))
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = GaigsPanel,
                        contentColor = GaigsText
                    ) {
                        listOf(
                            Triple(GaigsRoute.Overview, "Home", Icons.Default.Dashboard),
                            Triple(GaigsRoute.Feed, "Feed", Icons.Default.DynamicFeed),
                            Triple(GaigsRoute.Governance, "Decide", Icons.Default.HowToVote),
                            Triple(GaigsRoute.Communities, "Societies", Icons.Default.Groups),
                            Triple(GaigsRoute.Services, "Work", Icons.Default.WorkOutline),
                            Triple(GaigsRoute.JarvisHub, "JARVIS", Icons.Default.SmartToy)
                        ).forEach { (route, title, icon) ->
                            NavigationRailItem(
                                selected = uiState.currentRoute == route,
                                onClick = { viewModel.navigate(route) },
                                icon = { Icon(icon, contentDescription = null) },
                                label = { Text(title) }
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    GaigsScreenHost(uiState = uiState, viewModel = viewModel)
                }
            }
        }
    }

    if (showJarvisSheet) {
        JarvisAssistantSheet(
            uiState = uiState,
            viewModel = viewModel,
            onDismiss = { showJarvisSheet = false }
        )
    }

    if (showNotifications) {
        NotificationsDialog(
            notifications = uiState.persisted.notifications,
            onDismiss = { showNotifications = false },
            onMarkRead = { viewModel.markNotificationsRead() }
        )
    }

    uiState.latestBallotReceipt?.let { rec ->
        BallotReceiptDialog(receipt = rec, onDismiss = { viewModel.dismissBallotReceipt() })
    }

    uiState.ledgerVerifyResult?.let { res ->
        LedgerVerifyDialog(result = res, onDismiss = { viewModel.dismissLedgerVerify() })
    }

    when (uiState.pendingDraftType) {
        "post" -> PostComposerDialog(
            initialTitle = uiState.pendingDraftTitle,
            initialText = uiState.pendingDraftText,
            initialLocation = uiState.pendingDraftLocation,
            initialScope = uiState.pendingDraftScope,
            hasApproxCoords = uiState.persisted.user?.lat != null,
            onDismiss = { viewModel.clearPendingDraft() },
            onSubmit = { type, scope, text, location, mediaUri, shareCoords ->
                viewModel.createPost(type, scope, text, location, mediaUri, shareCoords)
                viewModel.clearPendingDraft()
            }
        )
        "proposal" -> ProposalComposerDialog(
            initialTitle = uiState.pendingDraftTitle,
            onDismiss = { viewModel.clearPendingDraft() },
            onSubmit = { title, ruleKey, scope, summary, evidence, budget ->
                viewModel.createProposal(title, ruleKey, scope, summary, evidence, budget)
                viewModel.clearPendingDraft()
            }
        )
    }
}

@Composable
private fun GaigsScreenHost(
    uiState: GaigsUiState,
    viewModel: GaigsViewModel
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 840.dp)
    ) {
        when (uiState.currentRoute) {
            GaigsRoute.Overview -> OverviewScreen(uiState, viewModel)
            GaigsRoute.Feed -> FeedScreen(uiState, viewModel)
            GaigsRoute.Governance -> GovernanceScreen(uiState, viewModel)
            GaigsRoute.Projects -> ProjectsScreen(uiState, viewModel)
            GaigsRoute.Treasury -> TreasuryScreen(uiState, viewModel)
            GaigsRoute.Services -> ServicesScreen(uiState, viewModel)
            GaigsRoute.Communities -> CommunitiesScreen(uiState, viewModel)
            GaigsRoute.CommunityAdmin -> CommunityAdminScreen(uiState, viewModel)
            GaigsRoute.Constitution -> ConstitutionScreen(uiState, viewModel)
            GaigsRoute.Messages -> MessagesScreen(uiState, viewModel)
            GaigsRoute.Map -> MapScreen(uiState, viewModel)
            GaigsRoute.JarvisHub -> JarvisHubScreen(uiState, viewModel)
            GaigsRoute.MissionDesk -> MissionDeskScreen(uiState, viewModel)
            GaigsRoute.Library -> LibraryScreen(uiState, viewModel)
            GaigsRoute.VideoFeed -> VideoFeedScreen(uiState, viewModel)
            GaigsRoute.Emergency -> EmergencyScreen(uiState, viewModel)
            GaigsRoute.News -> NewsScreen(uiState, viewModel)
            GaigsRoute.Companies -> CompaniesScreen(uiState, viewModel)
            GaigsRoute.HumanityLab -> HumanityLabScreen(uiState, viewModel)
            GaigsRoute.Crew -> CrewScreen(uiState, viewModel)
            GaigsRoute.Operations -> OperationsScreen(uiState, viewModel)
            GaigsRoute.Dao -> DaoScreen(uiState)
            GaigsRoute.GlobalPulse -> GlobalPulseScreen(uiState, viewModel)
            GaigsRoute.Profile -> ProfileScreen(uiState, viewModel)
            GaigsRoute.Settings -> SettingsScreen(uiState, viewModel)
        }
    }
}
