package com.example.astralite

import android.os.Bundle
import com.example.astralite.background.ForecastNotifications
import com.example.astralite.ui.screens.forecast.ForecastScreen
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.astralite.ui.screens.auth.AuthScreen
import com.example.astralite.ui.screens.profile.ProfileScreen
import com.example.astralite.ui.theme.AstraliteTheme
import com.example.astralite.ui.viewmodel.AuthViewModel
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.astralite.data.local.JournalDatabase
import com.example.astralite.data.repository.JournalRepository
import com.example.astralite.ui.viewmodel.JournalViewModel
import com.example.astralite.ui.screens.journal.JournalScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { AstraliteTheme(darkTheme = false, dynamicColor = false) { AstraApp() } }
    }
}

@Composable
fun AstraApp() {
    val auth: AuthViewModel = viewModel()
    val state by auth.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current.applicationContext
    val uid = state.uid
    DisposableEffect(uid) {
        if (uid != null) ForecastNotifications.ensureScheduled(context, uid)
        onDispose {
            // Stop private work on logout/account switch, not on Activity recreation.
            if (uid != null && com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid != uid)
                ForecastNotifications.stop(context, uid)
        }
    }
    LavenderBackground {
        when {
            state.uid != null -> key(state.uid) { SignedInApp(auth, requireNotNull(state.uid)) }
            state.guest -> GuestApp(auth)
            else -> AuthScreen(state, auth)
        }
    }
}

@Composable
private fun GuestApp(auth: AuthViewModel) {
    Scaffold(containerColor = Color.Transparent, bottomBar = {
        Surface { Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Guest mode")
            Button(onClick = auth::logout) { Text("Sign in / Sign up") }
        } }
    }) { padding -> Box(Modifier.padding(padding)) { ZodiacScreen() } }
}

@Composable
private fun SignedInApp(auth: AuthViewModel, uid: String) {
    val state by auth.uiState.collectAsStateWithLifecycle()
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    Scaffold(containerColor = Color.Transparent, bottomBar = {
        NavigationBar {
            listOf("Forecast" to "zodiac", "Journal" to "journal", "Profile" to "profile").forEach { (title, route) ->
                NavigationBarItem(selected = backStack?.destination?.route == route, onClick = {
                    nav.navigate(route) { launchSingleTop = true; popUpTo("zodiac") { saveState = true }; restoreState = true }
                }, icon = { Text("✦") }, label = { Text(title) })
            }
        }
    }) { padding ->
        NavHost(navController = nav, startDestination = "zodiac", modifier = Modifier.padding(padding)) {
            composable("zodiac") { ForecastScreen(state.profile, state.isLoading, state.error, auth::refreshProfile, { nav.navigate("profile") { launchSingleTop = true } }) }
            composable("journal") {
                val context = LocalContext.current.applicationContext
                val factory = remember(context, uid) {
                    viewModelFactory { initializer { JournalViewModel(JournalRepository(JournalDatabase.get(context).journalDao(), uid)) } }
                }
                val journal: JournalViewModel = viewModel(key = "journal-$uid", factory = factory)
                JournalScreen(journal)
            }
            composable("profile") { ProfileScreen(state, auth) }
        }
    }
}
