package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CreditScore
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Login
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.model.TxType
import com.example.data.repository.AuthRepository
import com.example.data.repository.BondhonRepository
import com.example.ui.components.ActionFeedbackBanner
import com.example.ui.screens.AccountingScreen
import com.example.ui.screens.CommunityAndAdminScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.GuestDashboardScreen
import com.example.ui.screens.LoansAndDuesScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.MembersAndBusinessesScreen
import com.example.ui.screens.ProfitAndReportsScreen
import com.example.ui.screens.QuickActionTarget
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.BondhonTheme
import com.example.ui.viewmodel.AuthViewModel
import com.example.ui.viewmodel.BondhonViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(AndroidColor.WHITE, AndroidColor.WHITE),
            navigationBarStyle = SystemBarStyle.light(AndroidColor.WHITE, AndroidColor.WHITE)
        )
        setContent {
            BondhonTheme(darkTheme = false) {
                BondhonRoot()
            }
        }
    }
}

private enum class MainTab(
    val route: String,
    val labelBn: String,
    val icon: ImageVector
) {
    DASHBOARD("dashboard", "ড্যাশবোর্ড", Icons.Default.Dashboard),
    MEMBERS("members", "সদস্য ও ব্যবসা", Icons.Default.Group),
    ACCOUNTING("accounting", "হিসাব", Icons.Default.AccountBalance),
    LOANS("loans", "ঋণ ও চাঁদা", Icons.Default.CreditScore),
    REPORTS("reports", "রিপোর্ট", Icons.Default.Assessment),
    COMMUNITY("community", "নোটিশ ও প্রশাসন", Icons.Default.Forum)
}

@Composable
fun BondhonRoot() {
    var splashFinished by remember { mutableStateOf(false) }
    var showLoginScreen by remember { mutableStateOf(false) }
    val authRepository = remember { AuthRepository() }
    val currentUser by authRepository.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    if (!splashFinished) {
        SplashScreen(onFinished = { splashFinished = true })
        return
    }

    val user = currentUser
    if (user == null) {
        if (showLoginScreen) {
            val authViewModel: AuthViewModel = viewModel(
                factory = viewModelFactory { initializer { AuthViewModel(authRepository) } }
            )
            LoginScreen(
                authViewModel = authViewModel,
                onBackToDashboard = { showLoginScreen = false }
            )
        } else {
            GuestMainShell(onOpenLogin = { showLoginScreen = true })
        }
    } else {
        LaunchedEffect(user.uid) {
            showLoginScreen = false
        }
        key(user.uid) {
            LaunchedEffect(user.uid) {
                authRepository.ensureUserProfileBootstrapped(user)
                authRepository.syncFcmToken(user.uid)
            }
            val bondhonViewModel: BondhonViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        BondhonViewModel(
                            currentUserId = user.uid,
                            repository = BondhonRepository(),
                            authRepository = authRepository
                        )
                    }
                }
            )
            BondhonMainShell(
                viewModel = bondhonViewModel,
                currentUserId = user.uid
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuestMainShell(onOpenLogin: () -> Unit) {
    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "ড্যাশবোর্ড",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                actions = {
                    FilledTonalButton(
                        onClick = onOpenLogin,
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .testTag("top_login_button")
                    ) {
                        Icon(Icons.Default.Login, contentDescription = "লগইন")
                        Spacer(Modifier.width(6.dp))
                        Text("লগইন")
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                NavigationBarItem(
                    selected = true,
                    onClick = {},
                    icon = { Icon(Icons.Default.Dashboard, contentDescription = "ড্যাশবোর্ড") },
                    label = { Text("ড্যাশবোর্ড") }
                )
                NavigationBarItem(
                    selected = false,
                    onClick = onOpenLogin,
                    icon = { Icon(Icons.Default.Group, contentDescription = "সদস্য") },
                    label = { Text("সদস্য") }
                )
                NavigationBarItem(
                    selected = false,
                    onClick = onOpenLogin,
                    icon = { Icon(Icons.Default.CreditScore, contentDescription = "ঋণ ও চাঁদা") },
                    label = { Text("ঋণ ও চাঁদা") }
                )
                NavigationBarItem(
                    selected = false,
                    onClick = onOpenLogin,
                    icon = { Icon(Icons.Default.Login, contentDescription = "লগইন") },
                    label = { Text("লগইন") }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            GuestDashboardScreen(onLoginClick = onOpenLogin)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BondhonMainShell(
    viewModel: BondhonViewModel,
    currentUserId: String
) {
    val context = LocalContext.current
    val perms by viewModel.permissions.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val banner by viewModel.bannerMessage.collectAsStateWithLifecycle()

    // Request POST_NOTIFICATIONS runtime permission on Android 13+
    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    var currentTab by remember { mutableStateOf(MainTab.DASHBOARD) }
    var pendingTxDialog by remember { mutableStateOf<TxType?>(null) }
    var pendingApplyLoan by remember { mutableStateOf(false) }
    var pendingCollectDue by remember { mutableStateOf(false) }
    var pendingPublishNotice by remember { mutableStateOf(false) }

    BackHandler(enabled = currentTab != MainTab.DASHBOARD) {
        currentTab = MainTab.DASHBOARD
    }

    val visibleTabs = remember(perms) {
        buildList {
            add(MainTab.DASHBOARD)
            add(MainTab.MEMBERS)
            if (perms.canEnterBusinessIncomeExpense || perms.canViewAccountingAndReconcile || perms.canCollectDuesAndInstallments) {
                add(MainTab.ACCOUNTING)
            }
            add(MainTab.LOANS)
            add(MainTab.REPORTS)
            add(MainTab.COMMUNITY)
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = currentTab.labelBn,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                actions = {
                    IconButton(
                        onClick = { viewModel.signOut(context) },
                        modifier = Modifier.testTag("sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "লগআউট")
                    }
                }
            )
        },
        bottomBar = {
            BoxWithConstraints {
                if (maxWidth < 600.dp) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        visibleTabs.forEach { tab ->
                            NavigationBarItem(
                                selected = currentTab == tab,
                                onClick = { currentTab = tab },
                                icon = { Icon(tab.icon, contentDescription = tab.labelBn) },
                                label = { Text(tab.labelBn, maxLines = 1) }
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val useRail = maxWidth >= 600.dp
            Row(modifier = Modifier.fillMaxSize()) {
                if (useRail) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        visibleTabs.forEach { tab ->
                            NavigationRailItem(
                                selected = currentTab == tab,
                                onClick = { currentTab = tab },
                                icon = { Icon(tab.icon, contentDescription = tab.labelBn) },
                                label = { Text(tab.labelBn) }
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    if (isBusy) {
                        LinearProgressIndicator(modifier = Modifier.padding(horizontal = 16.dp))
                    }
                    banner?.let { (success, msg) ->
                        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                            ActionFeedbackBanner(
                                isSuccess = success,
                                message = msg,
                                onDismiss = { viewModel.clearBanner() }
                            )
                        }
                    }

                    when (currentTab) {
                        MainTab.DASHBOARD -> DashboardScreen(
                            viewModel = viewModel,
                            currentUserId = currentUserId,
                            onNavigateTab = { route ->
                                currentTab = MainTab.entries.firstOrNull { it.route == route } ?: MainTab.DASHBOARD
                            },
                            onQuickAction = { action ->
                                when (action) {
                                    QuickActionTarget.ADD_INVESTMENT -> {
                                        pendingTxDialog = TxType.INVESTMENT
                                        currentTab = MainTab.ACCOUNTING
                                    }
                                    QuickActionTarget.RECORD_INCOME_EXPENSE -> {
                                        pendingTxDialog = TxType.INCOME
                                        currentTab = MainTab.ACCOUNTING
                                    }
                                    QuickActionTarget.CASH_BANK_TRANSFER -> {
                                        pendingTxDialog = TxType.TRANSFER
                                        currentTab = MainTab.ACCOUNTING
                                    }
                                    QuickActionTarget.APPROVE_TRANSACTIONS -> {
                                        pendingTxDialog = null
                                        currentTab = MainTab.ACCOUNTING
                                    }
                                    QuickActionTarget.COLLECT_DUE_OR_LOAN -> {
                                        pendingCollectDue = true
                                        currentTab = MainTab.LOANS
                                    }
                                    QuickActionTarget.APPLY_LOAN -> {
                                        pendingApplyLoan = true
                                        currentTab = MainTab.LOANS
                                    }
                                    QuickActionTarget.PUBLISH_NOTICE -> {
                                        pendingPublishNotice = true
                                        currentTab = MainTab.COMMUNITY
                                    }
                                }
                            }
                        )

                        MainTab.MEMBERS -> MembersAndBusinessesScreen(viewModel = viewModel)

                        MainTab.ACCOUNTING -> AccountingScreen(
                            viewModel = viewModel,
                            currentUserId = currentUserId,
                            initialTxTypeDialog = pendingTxDialog,
                            onConsumeInitialDialog = { pendingTxDialog = null }
                        )

                        MainTab.LOANS -> LoansAndDuesScreen(
                            viewModel = viewModel,
                            currentUserId = currentUserId,
                            openApplyLoanOnStart = pendingApplyLoan,
                            openCollectDueOnStart = pendingCollectDue,
                            onConsumeQuickAction = {
                                pendingApplyLoan = false
                                pendingCollectDue = false
                            }
                        )

                        MainTab.REPORTS -> ProfitAndReportsScreen(
                            viewModel = viewModel,
                            currentUserId = currentUserId
                        )

                        MainTab.COMMUNITY -> CommunityAndAdminScreen(
                            viewModel = viewModel,
                            openPublishNoticeOnStart = pendingPublishNotice,
                            onConsumeQuickAction = { pendingPublishNotice = false }
                        )
                    }
                }
            }
        }
    }
}
