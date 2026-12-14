package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.model.WorkshopTransaction
import com.example.data.repository.DraftPreferencesRepository
import com.example.data.repository.WorkshopRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutUser
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.InputTransactionScreen
import com.example.ui.screens.ReceiptPreviewDialog
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.WeeklyRecapScreen
import com.example.ui.theme.KasKakiTheme
import com.example.ui.viewmodel.KasKakiViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

enum class KasTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    INPUT("Input Kas", Icons.Filled.AddBox, Icons.Outlined.AddBox, "tab_input"),
    HISTORY("Riwayat", Icons.Filled.History, Icons.Outlined.History, "tab_history"),
    WEEKLY("Mingguan", Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth, "tab_weekly"),
    SETTINGS("Bengkel", Icons.Filled.Settings, Icons.Outlined.Settings, "tab_settings")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KasKakiTheme {
                AppContent()
            }
        }
    }
}

@Composable
fun AppContent() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = {
                currentUser = Firebase.auth.currentUser
            }
        )
    } else {
        val uid = user.uid
        key(uid) {
            KasKakiMainShell(
                currentUserId = uid,
                userEmail = user.email,
                userDisplayName = user.displayName
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KasKakiMainShell(
    currentUserId: String,
    userEmail: String?,
    userDisplayName: String?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: KasKakiViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                KasKakiViewModel(
                    repository = WorkshopRepository(db),
                    draftRepository = DraftPreferencesRepository(app.applicationContext),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val transactionsState by viewModel.transactionsState.collectAsStateWithLifecycle()
    val profile by viewModel.profileState.collectAsStateWithLifecycle()
    val allTimeSummary by viewModel.allTimeSummary.collectAsStateWithLifecycle()
    val weeklyRecaps by viewModel.weeklyRecaps.collectAsStateWithLifecycle()
    val draft by viewModel.draft.collectAsStateWithLifecycle()
    val splitCalculation by viewModel.splitCalculation.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val lastAutoSaveLabel by viewModel.lastAutoSaveLabel.collectAsStateWithLifecycle()
    val feedbackMessage by viewModel.feedbackMessage.collectAsStateWithLifecycle()

    var activeTab by rememberSaveable { mutableStateOf(KasTab.INPUT) }
    var receiptToPreview by remember { mutableStateOf<WorkshopTransaction?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(feedbackMessage) {
        val msg = feedbackMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedbackMessage()
        }
    }

    // Handle system Back cleanly when on secondary tabs or receipt overlay
    BackHandler(enabled = receiptToPreview != null || activeTab != KasTab.INPUT) {
        if (receiptToPreview != null) {
            receiptToPreview = null
        } else if (activeTab != KasTab.INPUT) {
            activeTab = KasTab.INPUT
        }
    }

    if (receiptToPreview != null) {
        ReceiptPreviewDialog(
            transaction = receiptToPreview!!,
            profile = profile,
            onDismiss = { receiptToPreview = null }
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 680.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Column(horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                            Text(
                                text = profile.workshopName.ifBlank { "KasKaki" },
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = when (activeTab) {
                                    KasTab.INPUT -> "Input Kas & Bagi Hasil"
                                    KasTab.HISTORY -> "Riwayat & Saldo Akumulasi"
                                    KasTab.WEEKLY -> "Rekap Mingguan (Senin–Minggu)"
                                    KasTab.SETTINGS -> "Pengaturan Bengkel"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        KasTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.tag)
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
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(88.dp)
                    ) {
                        Spacer(modifier = Modifier.weight(0.1f))
                        KasTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (activeTab) {
                        KasTab.INPUT -> {
                            InputTransactionScreen(
                                draft = draft,
                                splitCalculation = splitCalculation,
                                isSaving = isSaving,
                                lastAutoSaveLabel = lastAutoSaveLabel,
                                viewModel = viewModel,
                                onPrintReceipt = { savedTx -> receiptToPreview = savedTx }
                            )
                        }

                        KasTab.HISTORY -> {
                            HistoryScreen(
                                transactionsState = transactionsState,
                                summary = allTimeSummary,
                                onPrintReceipt = { tx -> receiptToPreview = tx },
                                onToggleSettlement = viewModel::toggleSettlementStatus,
                                onDeleteTransaction = viewModel::deleteTransaction
                            )
                        }

                        KasTab.WEEKLY -> {
                            WeeklyRecapScreen(
                                transactionsState = transactionsState,
                                weeklyRecaps = weeklyRecaps,
                                onMarkWeekSettlement = viewModel::markWeekSettlement,
                                onToggleTransactionSettlement = viewModel::toggleSettlementStatus,
                                onPrintReceipt = { tx -> receiptToPreview = tx }
                            )
                        }

                        KasTab.SETTINGS -> {
                            SettingsScreen(
                                profile = profile,
                                userEmail = userEmail,
                                userDisplayName = userDisplayName,
                                isSaving = isSaving,
                                onSaveProfile = viewModel::saveWorkshopProfile,
                                onSignOut = {
                                    signOutUser(
                                        credentialManager = credentialManager,
                                        scope = scope
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
