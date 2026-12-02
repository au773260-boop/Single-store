package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.auth.authStateFlow
import com.example.auth.signOutUser
import com.example.data.StoreApp
import com.example.data.StoreRepository
import com.example.data.UiState
import com.example.ui.screens.AdminManageScreen
import com.example.ui.screens.AppDetailSheet
import com.example.ui.screens.AppEditorSheet
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.SavedAppsScreen
import com.example.util.ApkDownloadHelper
import com.example.util.DownloadLaunchResult
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

enum class StoreTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    EXPLORE(R.string.nav_explore, Icons.Rounded.Storefront, Icons.Outlined.Storefront),
    SAVED(R.string.nav_saved, Icons.Rounded.Bookmark, Icons.Outlined.BookmarkBorder),
    MANAGE(R.string.nav_manage, Icons.Rounded.AdminPanelSettings, Icons.Outlined.AdminPanelSettings)
}

@Composable
fun AppNavigation(
    dynamicColorEnabled: Boolean,
    onToggleDynamicColor: (Boolean) -> Unit,
    auth: FirebaseAuth = Firebase.auth
) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        val uid = user.uid
        key(uid) {
            AuthenticatedStoreShell(
                currentUser = user,
                dynamicColorEnabled = dynamicColorEnabled,
                onToggleDynamicColor = onToggleDynamicColor
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedStoreShell(
    currentUser: FirebaseUser,
    dynamicColorEnabled: Boolean,
    onToggleDynamicColor: (Boolean) -> Unit
) {
    val uid = currentUser.uid
    val isAdmin = currentUser.email == StoreRepository.ADMIN_EMAIL && currentUser.isEmailVerified
    val displayName = currentUser.displayName?.takeIf { it.isNotBlank() } ?: "Single Store Member"

    val viewModel: StoreViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                StoreViewModel(
                    repository = StoreRepository(db),
                    currentUserId = uid,
                    isAdmin = isAdmin,
                    currentUserDisplayName = displayName
                )
            }
        }
    )

    val appsState by viewModel.appsState.collectAsStateWithLifecycle()
    val favoriteIds by viewModel.favoriteIdsState.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val selectedAppId by viewModel.selectedAppId.collectAsStateWithLifecycle()
    val reviewsState by viewModel.reviewsState.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableStateOf(StoreTab.EXPLORE) }
    var showAppEditor by remember { mutableStateOf(false) }
    var editingApp by remember { mutableStateOf<StoreApp?>(null) }
    var showAccountSheet by remember { mutableStateOf(false) }

    val visibleTabs = remember(isAdmin) {
        if (isAdmin) StoreTab.entries else listOf(StoreTab.EXPLORE, StoreTab.SAVED)
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val openDownloadLink: (StoreApp) -> Unit = { app ->
        when (val result = ApkDownloadHelper.launchAppDownload(context, app)) {
            is DownloadLaunchResult.Started -> {
                viewModel.recordDownload(app.id)
                result.message?.let { viewModel.notifyMessage(it) }
            }
            is DownloadLaunchResult.Failed -> {
                viewModel.notifyMessage(result.errorMessage)
            }
        }
    }

    if (selectedTab != StoreTab.EXPLORE && !showAppEditor && selectedAppId == null && !showAccountSheet) {
        BackHandler { selectedTab = StoreTab.EXPLORE }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    ),
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.single_store_logo_1796187806686),
                                contentDescription = stringResource(R.string.app_name),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.headlineSmall
                            )
                            if (isAdmin) {
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = "OWNER",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { showAccountSheet = true },
                            modifier = Modifier.testTag("account_button")
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = CircleShape,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Person,
                                        contentDescription = "Account menu",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                )
            },
            floatingActionButton = {
                if (isAdmin && (selectedTab == StoreTab.EXPLORE || selectedTab == StoreTab.MANAGE)) {
                    FloatingActionButton(
                        onClick = {
                            editingApp = null
                            showAppEditor = true
                        },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.testTag("fab_list_app")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.action_list_app))
                    }
                }
            },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        visibleTabs.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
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
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(Modifier.height(12.dp))
                        visibleTabs.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag("nav_rail_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .widthIn(max = 760.dp)
                            .fillMaxSize()
                    ) {
                        when (selectedTab) {
                            StoreTab.EXPLORE -> ExploreScreen(
                                appsState = appsState,
                                favoriteIds = favoriteIds,
                                searchQuery = searchQuery,
                                selectedCategory = selectedCategory,
                                isAdmin = isAdmin,
                                onSearchQueryChange = viewModel::setSearchQuery,
                                onCategorySelected = viewModel::setSelectedCategory,
                                onOpenApp = { viewModel.openAppDetails(it.id) },
                                onGetApp = openDownloadLink,
                                onToggleFavorite = { app ->
                                    viewModel.toggleFavorite(app.id, favoriteIds.contains(app.id))
                                },
                                onListNewAppClick = {
                                    editingApp = null
                                    showAppEditor = true
                                }
                            )
                            StoreTab.SAVED -> SavedAppsScreen(
                                appsState = appsState,
                                favoriteIds = favoriteIds,
                                onOpenApp = { viewModel.openAppDetails(it.id) },
                                onGetApp = openDownloadLink,
                                onToggleFavorite = { app ->
                                    viewModel.toggleFavorite(app.id, favoriteIds.contains(app.id))
                                }
                            )
                            StoreTab.MANAGE -> if (isAdmin) {
                                AdminManageScreen(
                                    appsState = appsState,
                                    onAddApp = {
                                        editingApp = null
                                        showAppEditor = true
                                    },
                                    onEditApp = { app ->
                                        editingApp = app
                                        showAppEditor = true
                                    },
                                    onTogglePublished = viewModel::toggleAppPublished,
                                    onDeleteApp = { app -> viewModel.deleteApp(app) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val selectedApp = (appsState as? UiState.Success)?.data?.firstOrNull { it.id == selectedAppId }
    if (selectedApp != null) {
        AppDetailSheet(
            app = selectedApp,
            isFavorite = favoriteIds.contains(selectedApp.id),
            isAdmin = isAdmin,
            currentUserId = uid,
            reviewsState = reviewsState,
            onDismiss = { viewModel.openAppDetails(null) },
            onGetApp = { openDownloadLink(selectedApp) },
            onToggleFavorite = {
                viewModel.toggleFavorite(selectedApp.id, favoriteIds.contains(selectedApp.id))
            },
            onEditApp = {
                editingApp = selectedApp
                viewModel.openAppDetails(null)
                showAppEditor = true
            },
            onSubmitReview = { rating, comment, hasExisting ->
                viewModel.submitReview(selectedApp.id, rating, comment, hasExisting)
            },
            onDeleteReview = {
                viewModel.deleteReview(selectedApp.id)
            }
        )
    }

    if (showAppEditor && isAdmin) {
        val currentEdit = editingApp
        AppEditorSheet(
            existingApp = currentEdit,
            isSaving = isSaving,
            defaultDeveloperName = displayName,
            onDismiss = {
                showAppEditor = false
                editingApp = null
            },
            onSave = { title, tagline, desc, dev, cat, ver, size, url, icon, hex, pub, feat ->
                viewModel.saveApp(
                    existingApp = currentEdit,
                    title = title,
                    tagline = tagline,
                    description = desc,
                    developerName = dev,
                    category = cat,
                    version = ver,
                    sizeLabel = size,
                    downloadUrl = url,
                    iconUrl = icon,
                    accentHex = hex,
                    published = pub,
                    featured = feat,
                    onComplete = {
                        showAppEditor = false
                        editingApp = null
                    }
                )
            },
            onDelete = if (currentEdit != null) {
                {
                    viewModel.deleteApp(currentEdit) {
                        showAppEditor = false
                        editingApp = null
                    }
                }
            } else null
        )
    }

    if (showAccountSheet) {
        BackHandler { showAccountSheet = false }
        ModalBottomSheet(
            onDismissRequest = { showAccountSheet = false },
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.headlineSmall
                )
                if (!currentUser.email.isNullOrBlank()) {
                    Text(
                        text = currentUser.email.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (isAdmin) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = "Store Owner — you have exclusive permission to list, edit, and remove apps.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Wallpaper dynamic colors",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Blend Material You palette on Android 12+",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = dynamicColorEnabled,
                            onCheckedChange = onToggleDynamicColor,
                            modifier = Modifier.testTag("dynamic_color_switch")
                        )
                    }
                }

                OutlinedButton(
                    onClick = {
                        showAccountSheet = false
                        signOutUser(credentialManager, scope)
                    },
                    shape = RoundedCornerShape(14.dp),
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
                    Spacer(Modifier.size(8.dp))
                    Text(stringResource(R.string.action_sign_out))
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}
