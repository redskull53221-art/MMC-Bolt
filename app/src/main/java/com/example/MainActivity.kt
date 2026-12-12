package com.example

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.firebase.attemptAutoSignIn
import com.example.data.firebase.authStateFlow
import com.example.data.firebase.configureAppCheck
import com.example.data.firebase.signOutUser
import com.example.data.share.ShareLinkHelper
import com.example.domain.model.ThemeMode
import com.example.ui.screens.ChatHomeScreen
import com.example.ui.theme.MmcBoltTheme
import com.example.ui.viewmodel.MmcBoltViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    private var incomingShareLink by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before rendering UI or creating ViewModels.
        configureAppCheck(this, intent)
        incomingShareLink = ShareLinkHelper.extractShareId(intent?.dataString)

        enableEdgeToEdge()
        setContent {
            MmcBoltRoot(
                pendingSharedLink = incomingShareLink,
                onConsumeSharedLink = { incomingShareLink = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        ShareLinkHelper.extractShareId(intent.dataString)?.let { shareId ->
            incomingShareLink = shareId
        }
    }
}

@Composable
fun MmcBoltRoot(
    pendingSharedLink: String? = null,
    onConsumeSharedLink: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val currentUser by Firebase.auth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {},
            onUnauthenticated = {},
            scope = scope
        )
    }

    val uidKey = currentUser?.uid ?: "guest"

    key(uidKey) {
        val viewModel: MmcBoltViewModel = viewModel(
            key = uidKey,
            factory = MmcBoltViewModel.provideFactory(currentUser?.uid)
        )
        val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()
        val loadedSettings = appSettings
        if (loadedSettings != null) {
            val systemDark = isSystemInDarkTheme()
            val useDarkTheme = ThemeMode.resolveIsDark(loadedSettings.themeMode, systemDark)

            DisposableEffect(context, useDarkTheme) {
                (context as? ComponentActivity)?.enableEdgeToEdge(
                    statusBarStyle = if (useDarkTheme) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    },
                    navigationBarStyle = if (useDarkTheme) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    }
                )
                onDispose {}
            }

            MmcBoltTheme(
                darkTheme = useDarkTheme,
                dynamicColor = loadedSettings.dynamicColorEnabled
            ) {
                ChatHomeScreen(
                    viewModel = viewModel,
                    pendingSharedLink = pendingSharedLink,
                    onConsumeSharedLink = onConsumeSharedLink,
                    onSignOut = {
                        signOutUser(credentialManager, scope)
                    }
                )
            }
        }
    }
}
