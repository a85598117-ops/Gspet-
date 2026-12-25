package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.AppLanguage
import com.example.core.AppStrings
import com.example.core.LocalAppStrings
import com.example.data.GspetRepository
import com.example.ui.GspetMainShell
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutUser
import com.example.ui.theme.GspetTheme
import com.example.ui.viewmodel.GspetViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GspetTheme {
                GspetAppRoot()
            }
        }
    }
}

@Composable
fun GspetAppRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    var languageName by rememberSaveable { mutableStateOf(AppLanguage.EN.name) }
    val language = AppLanguage.entries.firstOrNull { it.name == languageName } ?: AppLanguage.EN
    val strings = AppStrings.forLanguage(language)
    val toggleLanguage = {
        languageName = if (language == AppLanguage.EN) AppLanguage.HI.name else AppLanguage.EN.name
    }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth -> currentUser = auth.currentUser }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    CompositionLocalProvider(LocalAppStrings provides strings) {
        val user = currentUser
        if (user == null) {
            AuthScreen(
                language = language,
                onToggleLanguage = toggleLanguage,
                onAuthSuccess = { currentUser = Firebase.auth.currentUser }
            )
        } else {
            val uid = user.uid
            key(uid) {
                val vm: GspetViewModel = viewModel(
                    key = uid,
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY]) {
                                "APPLICATION_KEY missing from CreationExtras"
                            }
                            val dbId = app.getString(R.string.firestore_database_id)
                            val db = FirebaseFirestore.getInstance(dbId)
                            GspetViewModel(
                                repository = GspetRepository(db),
                                currentUserId = uid
                            )
                        }
                    }
                )
                GspetMainShell(
                    viewModel = vm,
                    language = language,
                    onToggleLanguage = toggleLanguage,
                    onSignOut = {
                        signOutUser(
                            credentialManager = credentialManager,
                            scope = scope,
                            onSignOutComplete = { currentUser = null }
                        )
                    }
                )
            }
        }
    }
}
