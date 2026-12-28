package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.maya.auth.attemptAutoSignIn
import com.example.maya.auth.signOut
import com.example.maya.config.configureAppCheck
import com.example.maya.data.MayaRepository
import com.example.maya.ui.MayaViewModel
import com.example.maya.ui.screens.AuthScreen
import com.example.maya.ui.screens.ChatScreen
import com.example.maya.ui.screens.CodeLabScreen
import com.example.maya.ui.screens.ControlScreen
import com.example.maya.ui.screens.MemoryScreen
import com.example.maya.voice.MayaVoiceManager
import com.example.ui.theme.MayaTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

enum class MayaDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    CHAT("chat", R.string.nav_chat, Icons.Rounded.ChatBubble, Icons.Outlined.ChatBubbleOutline),
    VISION("vision", R.string.nav_vision, Icons.Rounded.Devices, Icons.Outlined.Devices),
    CODE("code", R.string.nav_code, Icons.Rounded.Code, Icons.Outlined.Code),
    MEMORY("memory", R.string.nav_memory, Icons.Rounded.Psychology, Icons.Outlined.Psychology)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure App Check with launch intent before any UI, ViewModel, or Firebase AI calls.
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        setContent {
            MayaTheme {
                Surface(color = MaterialTheme.colorScheme.background) {
                    MayaRoot()
                }
            }
        }
    }
}

@Composable
private fun MayaRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        if (currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        val uid = user.uid
        val displayName = user.displayName.orEmpty()
        val email = user.email.orEmpty()
        key(uid) {
            MayaAuthenticatedShell(
                userId = uid,
                defaultDisplayName = displayName,
                userEmail = email,
                onSignOut = {
                    signOut(
                        credentialManager = credentialManager,
                        scope = scope,
                        onSignOutComplete = { currentUser = null }
                    )
                }
            )
        }
    }
}

@Composable
private fun MayaAuthenticatedShell(
    userId: String,
    defaultDisplayName: String,
    userEmail: String,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val repository = remember(context) { MayaRepository(context.applicationContext) }
    val vm: MayaViewModel = viewModel(
        key = userId,
        factory = viewModelFactory {
            initializer {
                MayaViewModel(
                    userId = userId,
                    defaultDisplayName = defaultDisplayName,
                    repository = repository
                )
            }
        }
    )

    val voiceManager = remember(context) { MayaVoiceManager(context.applicationContext) }
    DisposableEffect(voiceManager) {
        onDispose { voiceManager.release() }
    }

    var currentTab by rememberSaveable { mutableStateOf(MayaDestination.CHAT) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val banner by vm.actionBanner.collectAsStateWithLifecycle()

    LaunchedEffect(banner) {
        val msg = banner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            vm.clearBanner()
        }
    }

    val showSnackbar: (String) -> Unit = { msg ->
        scope.launch {
            snackbarHostState.showSnackbar(msg)
        }
    }

    if (currentTab != MayaDestination.CHAT) {
        BackHandler {
            currentTab = MayaDestination.CHAT
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        MayaDestination.entries.forEach { dest ->
                            val selected = currentTab == dest
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = dest },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes), maxLines = 1) },
                                modifier = Modifier.testTag("nav_${dest.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            if (useRail) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    NavigationRail(
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets(0))
                    ) {
                        MayaDestination.entries.forEach { dest ->
                            val selected = currentTab == dest
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = dest },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes), maxLines = 1) },
                                modifier = Modifier.testTag("nav_${dest.route}")
                            )
                        }
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        MayaTabContent(currentTab, vm, voiceManager, userEmail, onSignOut, showSnackbar)
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    MayaTabContent(currentTab, vm, voiceManager, userEmail, onSignOut, showSnackbar)
                }
            }
        }
    }
}

@Composable
private fun MayaTabContent(
    tab: MayaDestination,
    vm: MayaViewModel,
    voiceManager: MayaVoiceManager,
    userEmail: String,
    onSignOut: () -> Unit,
    showSnackbar: (String) -> Unit
) {
    when (tab) {
        MayaDestination.CHAT -> ChatScreen(
            viewModel = vm,
            voiceManager = voiceManager,
            onShowMessage = showSnackbar
        )

        MayaDestination.VISION -> ControlScreen(
            viewModel = vm,
            onShowMessage = showSnackbar
        )

        MayaDestination.CODE -> CodeLabScreen(
            viewModel = vm,
            onShowMessage = showSnackbar
        )

        MayaDestination.MEMORY -> MemoryScreen(
            viewModel = vm,
            userEmail = userEmail,
            onSignOut = onSignOut,
            onShowMessage = showSnackbar
        )
    }
}
