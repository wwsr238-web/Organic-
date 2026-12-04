package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOutUser
import com.example.data.AiDiscoveryRepository
import com.example.data.CampaignRepository
import com.example.data.MetaInsightsService
import com.example.data.UrlProcessorAndCdnService
import com.example.firebase.configureAppCheck
import com.example.model.TargetCountry
import com.example.model.UiState
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.PolicyIntegrityBanner
import com.example.ui.components.TargetCountrySelector
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DiscoveryScreen
import com.example.ui.screens.InfrastructureScreen
import com.example.ui.theme.LocalTier1Colors
import com.example.ui.theme.Tier1ReachTheme
import com.example.viewmodel.DashboardViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

enum class Tier1Tab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    DASHBOARD("dashboard", "Dashboard", Icons.Rounded.Dashboard, Icons.Outlined.Dashboard, "nav_dashboard"),
    INFRASTRUCTURE("infrastructure", "Edge CDN", Icons.Rounded.Public, Icons.Outlined.Public, "nav_infrastructure"),
    DISCOVERY("discovery", "Discovery", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_discovery"),
    ANALYTICS("analytics", "Analytics", Icons.Rounded.Analytics, Icons.Outlined.Analytics, "nav_analytics")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            Tier1ReachTheme {
                Tier1AppRoot()
            }
        }
    }
}

@Composable
fun Tier1AppRoot(auth: FirebaseAuth = Firebase.auth) {
    var currentUser by remember { mutableStateOf(auth.currentUser) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = auth.currentUser }
        )
    } else {
        key(user.uid) {
            AuthenticatedTier1Shell(user = user)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedTier1Shell(user: FirebaseUser) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val tier1Colors = LocalTier1Colors.current

    val viewModel: DashboardViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                DashboardViewModel(
                    repository = CampaignRepository(db),
                    aiRepository = AiDiscoveryRepository(),
                    cdnService = UrlProcessorAndCdnService(),
                    metaInsightsService = MetaInsightsService(),
                    currentUserId = user.uid,
                    userDisplayName = user.displayName ?: "Creator",
                    userEmail = user.email.orEmpty()
                )
            }
        }
    )

    val campaignsState by viewModel.campaignsState.collectAsStateWithLifecycle()
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val edgeState by viewModel.edgeBenchmarkState.collectAsStateWithLifecycle()
    val discoveryState by viewModel.discoveryState.collectAsStateWithLifecycle()
    val isSubmitting by viewModel.isSubmitting.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()

    var activeTab by rememberSaveable { mutableStateOf(Tier1Tab.DASHBOARD) }
    var discoveryPreselectId by rememberSaveable { mutableStateOf<String?>(null) }
    var showAccountSheet by rememberSaveable { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(actionMessage) {
        val msg = actionMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearActionMessage()
        }
    }

    if (activeTab != Tier1Tab.DASHBOARD) {
        BackHandler {
            activeTab = Tier1Tab.DASHBOARD
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.surface,
                        MaterialTheme.colorScheme.background
                    )
                )
            )
    ) {
        val useNavigationRail = maxWidth >= 640.dp

        Scaffold(
            containerColor = androidx.compose.ui.graphics.Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        Tier1Tab.entries.forEach { tab ->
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
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = tier1Colors.cyanAccent,
                                    selectedTextColor = tier1Colors.cyanAccent,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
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
                if (useNavigationRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Tier1Tab.entries.forEach { tab ->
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
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = tier1Colors.cyanAccent,
                                    selectedTextColor = tier1Colors.cyanAccent,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (activeTab) {
                        Tier1Tab.DASHBOARD -> DashboardScreen(
                            viewModel = viewModel,
                            campaignsState = campaignsState,
                            profileState = profileState,
                            isSubmitting = isSubmitting,
                            onOpenAccountSheet = { showAccountSheet = true },
                            onNavigateToDiscovery = { campaign ->
                                discoveryPreselectId = campaign?.id
                                activeTab = Tier1Tab.DISCOVERY
                            },
                            onNavigateToAnalytics = { activeTab = Tier1Tab.ANALYTICS }
                        )
                        Tier1Tab.INFRASTRUCTURE -> InfrastructureScreen(
                            viewModel = viewModel,
                            edgeState = edgeState
                        )
                        Tier1Tab.DISCOVERY -> DiscoveryScreen(
                            viewModel = viewModel,
                            campaignsState = campaignsState,
                            discoveryState = discoveryState,
                            preselectedCampaignId = discoveryPreselectId,
                            onShowMessage = { msg ->
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            }
                        )
                        Tier1Tab.ANALYTICS -> AnalyticsScreen(
                            viewModel = viewModel,
                            campaignsState = campaignsState,
                            isSubmitting = isSubmitting
                        )
                    }
                }
            }
        }
    }

    if (showAccountSheet) {
        val profile = (profileState as? UiState.Success)?.data
        var handleInput by remember(profile) {
            mutableStateOf(profile?.creatorHandle.orEmpty())
        }
        var preferredCountries by remember(profile) {
            mutableStateOf(
                profile?.preferredCountries?.map { TargetCountry.fromDisplayName(it) }
                    ?.ifEmpty { TargetCountry.entries }
                    ?: TargetCountry.entries
            )
        }

        ModalBottomSheet(
            onDismissRequest = { showAccountSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Creator Account & Policy",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, tier1Colors.borderStroke)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = user.displayName ?: "Creator",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        if (!user.email.isNullOrBlank()) {
                            Text(
                                text = user.email.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = tier1Colors.cyanAccent
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = handleInput,
                    onValueChange = { handleInput = it },
                    label = { Text("Public Instagram @Handle (Optional)") },
                    placeholder = { Text("@creator.handle") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Default Target Tier-1 Markets",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )

                TargetCountrySelector(
                    selectedCountries = preferredCountries,
                    onToggleCountry = { country ->
                        preferredCountries = if (country in preferredCountries) {
                            if (preferredCountries.size > 1) preferredCountries - country else preferredCountries
                        } else {
                            preferredCountries + country
                        }
                    }
                )

                GradientPrimaryButton(
                    text = "Save Creator Preferences",
                    onClick = {
                        viewModel.updateProfilePreferences(
                            creatorHandle = handleInput,
                            preferredCountries = preferredCountries.map { it.displayName },
                            analyticsAuthorized = profile?.analyticsAuthorized ?: false
                        )
                        showAccountSheet = false
                    },
                    testTag = "save_preferences_button"
                )

                PolicyIntegrityBanner(
                    title = "100% Free & Meta-Compliant",
                    body = "Zero ads, zero subscriptions, zero Instagram password collection, and zero fake engagement or view guarantees."
                )

                OutlinedButton(
                    onClick = {
                        showAccountSheet = false
                        signOutUser(
                            credentialManager = credentialManager,
                            scope = scope
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("sign_out_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Sign Out")
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}
