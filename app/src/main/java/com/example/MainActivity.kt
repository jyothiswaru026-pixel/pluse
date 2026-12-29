package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.viewmodel.initializer
import com.example.data.NexoraRepository
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.NexoraApp
import com.example.ui.theme.NexoraTheme
import com.example.ui.viewmodel.NexoraViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NexoraRoot()
        }
    }
}

@Composable
private fun NexoraRoot() {
    val auth = remember { Firebase.auth }
    var currentUser by remember { mutableStateOf(auth.currentUser) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    val signedInUser = currentUser
    if (signedInUser == null) {
        NexoraTheme(darkTheme = true) {
            AuthScreen(
                onAuthSuccess = { currentUser = auth.currentUser }
            )
        }
    } else {
        val context = LocalContext.current.applicationContext
        val uid = signedInUser.uid
        key(uid) {
            val viewModel: NexoraViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        val db = FirebaseFirestore.getInstance(
                            context.getString(R.string.firestore_database_id)
                        )
                        NexoraViewModel(
                            repository = NexoraRepository(db),
                            currentUserId = uid,
                            initialDisplayName = signedInUser.displayName ?: "Member",
                            initialPhotoUrl = signedInUser.photoUrl?.toString()
                        )
                    }
                }
            )
            val settings by viewModel.userSettings.collectAsStateWithLifecycle()
            NexoraTheme(darkTheme = settings?.darkTheme ?: false) {
                NexoraApp(
                    viewModel = viewModel,
                    userEmail = signedInUser.email,
                    onSignedOut = { currentUser = auth.currentUser }
                )
            }
        }
    }
}
