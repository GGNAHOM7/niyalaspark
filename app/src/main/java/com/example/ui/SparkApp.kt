package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.R
import com.example.core.signOutUser
import com.example.data.SavedIdea
import com.example.data.StreamState
import com.example.ui.components.NiyalaBrandLockup
import com.example.ui.components.PremiumBadgeChip
import com.example.ui.screens.AdminPaymentsScreen
import com.example.ui.screens.DailySparkScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.IdeaLabScreen
import com.example.ui.screens.IdeaMachineScreen
import com.example.ui.screens.MembershipScreen
import com.example.ui.screens.PaymentCheckoutScreen
import com.example.ui.screens.PaymentHistoryScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SparkCreatorScreen
import com.example.ui.screens.WhatIfScreen
import com.example.ui.theme.NiyalaSparkTheme
import com.example.ui.viewmodel.SparkViewModel
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.launch

enum class SparkDestination(
    val label: String,
    val shortLabel: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val showInBottomBar: Boolean = false,
    val adminOnly: Boolean = false
) {
    DASHBOARD("Dashboard", "Home", Icons.Rounded.Dashboard, Icons.Outlined.Dashboard, true),
    IDEA_MACHINE("Idea Machine", "Ideas", Icons.Rounded.Lightbulb, Icons.Outlined.Lightbulb, true),
    WHAT_IF("What If?", "What If?", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome, true),
    DAILY_SPARK("Daily Spark", "Daily", Icons.Rounded.Bolt, Icons.Outlined.Bolt, true),
    IDEA_LAB("Idea Lab", "Lab", Icons.Rounded.CollectionsBookmark, Icons.Outlined.CollectionsBookmark, true),
    SPARK_CREATOR("Spark Creator", "Creator", Icons.Rounded.RocketLaunch, Icons.Outlined.RocketLaunch),
    PROFILE("Profile", "Profile", Icons.Rounded.Person, Icons.Outlined.Person),
    MEMBERSHIP("Membership", "Plans", Icons.Rounded.WorkspacePremium, Icons.Outlined.WorkspacePremium),
    PAYO_CHECKOUT("Payo Checkout", "Checkout", Icons.Rounded.AccountBalance, Icons.Outlined.AccountBalance),
    PAYMENT_HISTORY("Payment History", "Payments", Icons.Rounded.ReceiptLong, Icons.Outlined.ReceiptLong),
    ADMIN_PAYMENTS("Admin Payments", "Admin", Icons.Rounded.AdminPanelSettings, Icons.Outlined.AdminPanelSettings, adminOnly = true),
    SETTINGS("Settings", "Settings", Icons.Rounded.Settings, Icons.Outlined.Settings)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SparkApp(
    firebaseUser: FirebaseUser?,
    viewModel: SparkViewModel,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val ideasState by viewModel.ideasState.collectAsStateWithLifecycle()
    val challengesState by viewModel.challengesState.collectAsStateWithLifecycle()
    val plansState by viewModel.plansState.collectAsStateWithLifecycle()
    val entitlementState by viewModel.entitlementState.collectAsStateWithLifecycle()
    val backendEntitlement by viewModel.verifiedBackendEntitlement.collectAsStateWithLifecycle()
    val paymentTransactionsState by viewModel.paymentTransactionsState.collectAsStateWithLifecycle()
    val payoConfig by viewModel.payoConfig.collectAsStateWithLifecycle()
    val checkoutOrderState by viewModel.checkoutOrderState.collectAsStateWithLifecycle()
    val isCheckingPaymentStatus by viewModel.isCheckingPaymentStatus.collectAsStateWithLifecycle()
    val paymentStatusError by viewModel.paymentStatusError.collectAsStateWithLifecycle()
    val awaitingBrowserReturnTxId by viewModel.awaitingBrowserReturnTxId.collectAsStateWithLifecycle()
    val adminSummaryState by viewModel.adminSummaryState.collectAsStateWithLifecycle()

    val ideaMachineState by viewModel.ideaMachineState.collectAsStateWithLifecycle()
    val whatIfState by viewModel.whatIfState.collectAsStateWithLifecycle()
    val randomPairState by viewModel.randomPairState.collectAsStateWithLifecycle()
    val dailyChallengeAiState by viewModel.dailyChallengeAiState.collectAsStateWithLifecycle()
    val sparkCreatorState by viewModel.sparkCreatorState.collectAsStateWithLifecycle()
    val preselectedIdea by viewModel.selectedIdeaForCreator.collectAsStateWithLifecycle()

    val profile = (profileState as? StreamState.Success)?.data
    val ideas = (ideasState as? StreamState.Success)?.data.orEmpty()
    val challenges = (challengesState as? StreamState.Success)?.data.orEmpty()
    val plans = (plansState as? StreamState.Success)?.data.orEmpty()
    val firestoreEntitlement = (entitlementState as? StreamState.Success)?.data
    val entitlement = when {
        firestoreEntitlement?.isActivePremium() == true -> firestoreEntitlement
        backendEntitlement?.isActivePremium() == true -> backendEntitlement
        else -> firestoreEntitlement ?: backendEntitlement
    }
    val transactions = (paymentTransactionsState as? StreamState.Success)?.data.orEmpty()

    val rawThemeMode = profile?.themeMode ?: "DARK"
    val isPremium = entitlement?.isActivePremium() == true
    val themeMode = if (!isPremium && rawThemeMode in listOf("OBSIDIAN_GOLD", "AURORA_EMBER")) "DARK" else rawThemeMode
    val isDarkTheme = themeMode != "LIGHT"
    val isAuthorizedAdmin = firebaseUser?.email?.equals(BuildConfig.ADMIN_EMAIL, ignoreCase = true) == true
    val visibleDestinations = remember(isAuthorizedAdmin) {
        SparkDestination.entries.filter { !it.adminOnly || isAuthorizedAdmin }
    }
    var currentDest by rememberSaveable { mutableStateOf(SparkDestination.DASHBOARD) }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onResumeCheckPaymentStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    if (currentDest != SparkDestination.DASHBOARD) {
        BackHandler {
            if (drawerState.isOpen) {
                scope.launch { drawerState.close() }
            } else {
                currentDest = SparkDestination.DASHBOARD
            }
        }
    }

    fun navigate(dest: SparkDestination) {
        currentDest = dest
        scope.launch {
            if (drawerState.isOpen) drawerState.close()
        }
    }

    fun developIdeaInCreator(idea: SavedIdea) {
        viewModel.selectIdeaForSparkCreator(idea)
        currentDest = SparkDestination.SPARK_CREATOR
    }

    fun handleSignOut() {
        signOutUser(
            credentialManager = CredentialManager.create(context),
            scope = scope,
            onSignOutComplete = onSignedOut
        )
    }

    NiyalaSparkTheme(themeMode = themeMode) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isExpanded = maxWidth >= 840.dp

            val screenContent: @Composable () -> Unit = {
                when (currentDest) {
                    SparkDestination.DASHBOARD -> DashboardScreen(
                        profile = profile,
                        ideas = ideas,
                        challenges = challenges,
                        plans = plans,
                        onNavigateToIdeaMachine = { navigate(SparkDestination.IDEA_MACHINE) },
                        onNavigateToWhatIf = { navigate(SparkDestination.WHAT_IF) },
                        onNavigateToDailySpark = { navigate(SparkDestination.DAILY_SPARK) },
                        onNavigateToIdeaLab = { navigate(SparkDestination.IDEA_LAB) },
                        onNavigateToSparkCreator = { navigate(SparkDestination.SPARK_CREATOR) },
                        onNavigateToMembership = { navigate(SparkDestination.MEMBERSHIP) },
                        isPremium = isPremium
                    )
                    SparkDestination.IDEA_MACHINE -> IdeaMachineScreen(
                        state = ideaMachineState,
                        isPremium = isPremium,
                        onGenerate = { cat, interests, mode -> viewModel.generateIdea(cat, interests, mode) },
                        onSaveIdea = { idea, col -> viewModel.saveIdea(idea, col) },
                        onDevelopIdea = { developIdeaInCreator(it) },
                        onOpenMembership = { navigate(SparkDestination.MEMBERSHIP) },
                        onMessage = { viewModel.emitMessage(it) }
                    )
                    SparkDestination.WHAT_IF -> WhatIfScreen(
                        state = whatIfState,
                        pairState = randomPairState,
                        isPremium = isPremium,
                        onGenerateRandomPair = { viewModel.generateRandomWhatIfPair() },
                        onGenerateInvention = { a, b, twist -> viewModel.generateWhatIf(a, b, twist) },
                        onSaveIdea = { idea, col -> viewModel.saveIdea(idea, col) },
                        onDevelopIdea = { developIdeaInCreator(it) },
                        onOpenMembership = { navigate(SparkDestination.MEMBERSHIP) },
                        onMessage = { viewModel.emitMessage(it) }
                    )
                    SparkDestination.DAILY_SPARK -> DailySparkScreen(
                        profile = profile,
                        challenges = challenges,
                        aiState = dailyChallengeAiState,
                        onGenerateToday = { cat -> viewModel.generateTodayChallenge(cat) },
                        onCompleteChallenge = { ch, ref -> viewModel.completeChallenge(ch, ref) }
                    )
                    SparkDestination.IDEA_LAB -> IdeaLabScreen(
                        ideas = ideas,
                        onAddManualIdea = { viewModel.saveIdea(it, it.collectionName) },
                        onUpdateIdea = viewModel::updateIdea,
                        onToggleFavorite = viewModel::toggleFavorite,
                        onDeleteIdea = viewModel::deleteIdea,
                        onDevelopIdea = { developIdeaInCreator(it) },
                        onMessage = { viewModel.emitMessage(it) }
                    )
                    SparkDestination.SPARK_CREATOR -> SparkCreatorScreen(
                        ideas = ideas,
                        plans = plans,
                        preselectedIdea = preselectedIdea,
                        aiState = sparkCreatorState,
                        isPremium = isPremium,
                        onGeneratePlan = { title, desc, goals, ideaId, depth ->
                            viewModel.generateProjectPlan(title, desc, goals, ideaId, depth)
                        },
                        onDeletePlan = viewModel::deletePlan,
                        onOpenMembership = { navigate(SparkDestination.MEMBERSHIP) },
                        onMessage = { viewModel.emitMessage(it) }
                    )
                    SparkDestination.PROFILE -> ProfileScreen(
                        firebaseUser = firebaseUser,
                        profile = profile,
                        savedIdeasCount = ideas.size,
                        plansCount = plans.size,
                        isDarkTheme = isDarkTheme,
                        onUpdateDisplayName = viewModel::updateDisplayName,
                        onToggleTheme = viewModel::setThemeMode,
                        onNavigateToMembership = { navigate(SparkDestination.MEMBERSHIP) },
                        onNavigateToSettings = { navigate(SparkDestination.SETTINGS) },
                        onSignOut = ::handleSignOut,
                        isPremium = isPremium
                    )
                    SparkDestination.MEMBERSHIP -> MembershipScreen(
                        profile = profile,
                        entitlement = entitlement,
                        payoConfig = payoConfig,
                        onSelectTheme = viewModel::selectThemeMode,
                        onStartCheckout = { navigate(SparkDestination.PAYO_CHECKOUT) },
                        onOpenHistory = { navigate(SparkDestination.PAYMENT_HISTORY) }
                    )
                    SparkDestination.PAYO_CHECKOUT -> PaymentCheckoutScreen(
                        config = payoConfig,
                        isBackendConnected = viewModel.isBackendConnected,
                        entitlement = entitlement,
                        checkoutState = checkoutOrderState,
                        latestTransaction = transactions.firstOrNull(),
                        isCheckingStatus = isCheckingPaymentStatus,
                        statusError = paymentStatusError,
                        awaitingBrowserReturn = !awaitingBrowserReturnTxId.isNullOrBlank(),
                        onCreatePayoOrder = { viewModel.startPayoCheckout() },
                        onRefreshStatus = { txId -> viewModel.refreshPaymentStatus(transactionId = txId) },
                        onOpenedPayoBrowser = viewModel::markOpenedPayoCheckout,
                        onResetOrder = viewModel::clearCheckoutOrder,
                        onCreateDemoRecord = viewModel::createIsolatedDemoRecord,
                        onBackToDashboard = { navigate(SparkDestination.DASHBOARD) },
                        onOpenHistory = { navigate(SparkDestination.PAYMENT_HISTORY) },
                        onMessage = viewModel::emitMessage
                    )
                    SparkDestination.PAYMENT_HISTORY -> PaymentHistoryScreen(
                        transactions = transactions,
                        onStartPayment = { navigate(SparkDestination.PAYO_CHECKOUT) }
                    )
                    SparkDestination.ADMIN_PAYMENTS -> AdminPaymentsScreen(
                        isAuthorizedAdmin = isAuthorizedAdmin,
                        isBackendConnected = viewModel.isBackendConnected,
                        summaryState = adminSummaryState,
                        onRefresh = viewModel::loadAdminSummary,
                        onReviewTransaction = viewModel::submitAdminReview
                    )
                    SparkDestination.SETTINGS -> SettingsScreen(
                        firebaseUser = firebaseUser,
                        profile = profile,
                        onSelectTheme = viewModel::selectThemeMode,
                        onNavigateToProfile = { navigate(SparkDestination.PROFILE) },
                        onNavigateToMembership = { navigate(SparkDestination.MEMBERSHIP) },
                        onSignOut = ::handleSignOut,
                        isPremium = isPremium
                    )
                }
            }

            if (isExpanded) {
                Row(modifier = Modifier.fillMaxSize()) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight(),
                        header = {
                            Box(modifier = Modifier.padding(vertical = 12.dp)) {
                                NiyalaBrandLockup(showAttribution = false, logoSize = 32.dp)
                            }
                        }
                    ) {
                        Column(
                            modifier = Modifier
                                .verticalScroll(rememberScrollState())
                                .padding(vertical = 6.dp)
                        ) {
                            visibleDestinations.forEach { dest ->
                                val selected = currentDest == dest
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigate(dest) },
                                    icon = {
                                        Icon(
                                            if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = { Text(dest.shortLabel, maxLines = 1) },
                                    modifier = Modifier.testTag("nav_${dest.name.lowercase()}")
                                )
                            }
                        }
                    }

                    Scaffold(
                        modifier = Modifier.weight(1f),
                        contentWindowInsets = WindowInsets.safeDrawing,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        topBar = {
                            TopAppBar(
                                title = {
                                    Text(
                                        currentDest.label,
                                        style = MaterialTheme.typography.titleLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                actions = {
                                    if (isPremium) {
                                        PremiumBadgeChip(
                                            onClick = { navigate(SparkDestination.MEMBERSHIP) }
                                        )
                                        Spacer(Modifier.width(6.dp))
                                    }
                                },
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = MaterialTheme.colorScheme.background
                                )
                            )
                        }
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            screenContent()
                        }
                    }
                }
            } else {
                ModalNavigationDrawer(
                    drawerState = drawerState,
                    drawerContent = {
                        ModalDrawerSheet(
                            modifier = Modifier.width(300.dp),
                            drawerContainerColor = MaterialTheme.colorScheme.surface
                        ) {
                            Column(
                                modifier = Modifier
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = 12.dp, vertical = 20.dp)
                            ) {
                                Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                    NiyalaBrandLockup(showAttribution = true, logoSize = 40.dp)
                                }
                                Spacer(Modifier.height(10.dp))
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Spacer(Modifier.height(10.dp))

                                visibleDestinations.forEach { dest ->
                                    val selected = currentDest == dest
                                    NavigationDrawerItem(
                                        selected = selected,
                                        onClick = { navigate(dest) },
                                        label = { Text(dest.label) },
                                        icon = {
                                            Icon(
                                                if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = null
                                            )
                                        },
                                        colors = NavigationDrawerItemDefaults.colors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                            selectedIconColor = MaterialTheme.colorScheme.primary
                                        ),
                                        modifier = Modifier
                                            .padding(vertical = 2.dp)
                                            .testTag("drawer_${dest.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                ) {
                    Scaffold(
                        contentWindowInsets = WindowInsets.safeDrawing,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        topBar = {
                            TopAppBar(
                                navigationIcon = {
                                    IconButton(
                                        onClick = { scope.launch { drawerState.open() } },
                                        modifier = Modifier.testTag("open_menu_button")
                                    ) {
                                        Icon(
                                            Icons.Rounded.Menu,
                                            contentDescription = stringResource(R.string.cd_menu)
                                        )
                                    }
                                },
                                title = {
                                    if (currentDest == SparkDestination.DASHBOARD) {
                                        NiyalaBrandLockup(showAttribution = false, logoSize = 28.dp)
                                    } else {
                                        Text(
                                            currentDest.label,
                                            style = MaterialTheme.typography.titleLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                },
                                actions = {
                                    if (isPremium) {
                                        PremiumBadgeChip(
                                            onClick = { navigate(SparkDestination.MEMBERSHIP) }
                                        )
                                    }
                                    IconButton(
                                        onClick = { navigate(SparkDestination.PROFILE) },
                                        modifier = Modifier.testTag("topbar_profile_button")
                                    ) {
                                        Icon(
                                            if (currentDest == SparkDestination.PROFILE) Icons.Rounded.Person else Icons.Outlined.Person,
                                            contentDescription = stringResource(R.string.nav_profile)
                                        )
                                    }
                                },
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = MaterialTheme.colorScheme.background
                                )
                            )
                        },
                        bottomBar = {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                windowInsets = WindowInsets.navigationBars
                            ) {
                                SparkDestination.entries.filter { it.showInBottomBar }.forEach { dest ->
                                    val selected = currentDest == dest
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { navigate(dest) },
                                        icon = {
                                            Icon(
                                                if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = dest.label
                                            )
                                        },
                                        label = { Text(dest.shortLabel, maxLines = 1) },
                                        modifier = Modifier.testTag("bottom_nav_${dest.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            screenContent()
                        }
                    }
                }
            }
        }
    }
}
