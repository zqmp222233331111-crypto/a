package com.example

import android.app.Application
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.prefs.UserPreferencesRepository
import com.example.firebase.attemptAutoSignIn
import com.example.firebase.configureAppCheck
import com.example.firebase.signOutUser
import com.example.model.UserSettings
import com.example.ui.MayaMainApp
import com.example.ui.screens.AuthScreen
import com.example.ui.theme.MayaTheme
import com.example.viewmodel.MayaViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Initialize Firebase App Check synchronously before any Firebase AI or Firestore calls
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        setContent {
            val context = LocalContext.current
            val app = context.applicationContext as Application
            val prefsRepo = remember(app) { UserPreferencesRepository(app) }
            val preAuthSettings by prefsRepo.settingsFlow.collectAsStateWithLifecycle(initialValue = UserSettings())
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
                if (Firebase.auth.currentUser == null) {
                    attemptAutoSignIn(
                        context = context,
                        credentialManager = credentialManager,
                        onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                        onUnauthenticated = { currentUser = null },
                        scope = scope
                    )
                }
            }

            val user = currentUser
            MayaTheme(darkThemeOverride = preAuthSettings.darkThemeOverride) {
                if (user == null) {
                    AuthScreen(
                        selectedLanguage = preAuthSettings.language,
                        onLanguageChange = { lang ->
                            scope.launch { prefsRepo.setLanguage(lang) }
                        },
                        onAuthSuccess = {
                            currentUser = Firebase.auth.currentUser
                        }
                    )
                } else {
                    key(user.uid) {
                        val vm: MayaViewModel = viewModel(
                            factory = MayaViewModel.factory(app, user.uid)
                        )
                        MayaMainApp(
                            viewModel = vm,
                            onSignOut = {
                                signOutUser(
                                    credentialManager = credentialManager,
                                    scope = scope,
                                    beforeFirebaseSignOut = { vm.cleanupBeforeSignOut() },
                                    onSignOutComplete = { currentUser = null }
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}
