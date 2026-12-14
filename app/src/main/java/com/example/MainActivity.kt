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
import com.example.firebase.configureAppCheck
import com.example.firebase.onGoogleSignInClicked
import com.example.firebase.signOutUser
import com.example.model.UserSettings
import com.example.ui.MayaMainApp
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

            val user = currentUser
            val activeUid = user?.uid ?: "local_guest"
            MayaTheme(darkThemeOverride = preAuthSettings.darkThemeOverride) {
                key(activeUid) {
                    val vm: MayaViewModel = viewModel(
                        factory = MayaViewModel.factory(app, activeUid)
                    )
                    MayaMainApp(
                        viewModel = vm,
                        isCloudSignedIn = user != null,
                        onSignInWithGoogle = { onResult ->
                            onGoogleSignInClicked(
                                context = context,
                                credentialManager = credentialManager,
                                onAuthSuccess = {
                                    currentUser = Firebase.auth.currentUser
                                    onResult(null)
                                },
                                onAuthError = { msg -> onResult(msg) },
                                scope = scope,
                                onAuthCancelled = { onResult(null) }
                            )
                        },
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
