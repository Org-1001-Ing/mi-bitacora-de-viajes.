package com.example.multistoreapp1001

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import androidx.navigation.compose.rememberNavController
import com.example.multistoreapp1001.auth.AccountStore
import com.example.multistoreapp1001.data.TripStore
import com.example.multistoreapp1001.navigation.AppNavHost
import com.example.multistoreapp1001.ui.theme.MultiStoreApp1001Theme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val account by lazy { AccountStore(applicationContext) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val owner = account.workspaceKey
            val previousOwner = remember { mutableStateOf(owner) }
            val newLogin = remember(owner) { owner != null && owner != previousOwner.value }
            val store = remember(owner) { TripStore(applicationContext, owner) }
            val dark = when (store.theme) {
                "Oscuro" -> true
                "Claro" -> false
                else -> isSystemInDarkTheme()
            }
            SideEffect {
                previousOwner.value = owner
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            MultiStoreApp1001Theme(dark = dark) {
                key(owner) {
                    AppNavHost(rememberNavController(), store, account, openAccount = newLogin)
                }
            }
        }
        acceptCallback(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        acceptCallback(intent)
    }

    private fun acceptCallback(intent: Intent) {
        if (intent.action == Intent.ACTION_VIEW) lifecycleScope.launch { account.handleCallback(intent.data) }
    }
}



