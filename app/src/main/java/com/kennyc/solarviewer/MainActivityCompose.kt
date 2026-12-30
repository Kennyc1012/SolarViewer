package com.kennyc.solarviewer

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.kennyc.solarviewer.auth.LoginScreen
import com.kennyc.solarviewer.data.AuthManager
import com.kennyc.solarviewer.data.AuthState
import com.kennyc.solarviewer.ui.AppTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@ExperimentalComposeUiApi
@AndroidEntryPoint
class MainActivityCompose : ComponentActivity() {

    @Inject
    lateinit var authManager: AuthManager

    private val systemsViewModel: SystemsViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        lifecycleScope.launch { authManager.refreshAuthState() }
        handleAuthIntent(intent)

        setContent {
            AppTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val authState by authManager.state.collectAsStateWithLifecycle()

                    val signIn: (() -> Unit) = remember {
                        {
                            lifecycleScope.launch {
                                CustomTabsIntent.Builder().build()
                                    .launchUrl(
                                        this@MainActivityCompose,
                                        authManager.buildAuthorizeUri()
                                    )
                            }
                        }
                    }

                    when (val s = authState) {
                        AuthState.Authorized -> MainScreen(systemsViewModel)

                        is AuthState.Error -> LoginScreen(
                            errorMessage = s.message,
                            onSignInClick = signIn
                        )

                        AuthState.Unauthorized,
                        AuthState.Unknown -> LoginScreen(onSignInClick = signIn)
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleAuthIntent(intent)
    }

    private fun handleAuthIntent(intent: Intent?) {
        val data = intent?.data ?: return
        if (!authManager.isCallback(data)) return
        lifecycleScope.launch { authManager.handleCallback(data) }
    }
}
