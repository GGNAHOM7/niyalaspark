package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.configureAppCheck
import com.example.data.SparkAiService
import com.example.data.SparkRepository
import com.example.ui.SparkApp
import com.example.ui.screens.AuthScreen
import com.example.ui.theme.NiyalaSparkTheme
import com.example.ui.viewmodel.SparkViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent BEFORE setContent, ViewModels, or Firebase ops
        configureAppCheck(this, intent)

        // STEP 2: Enable Edge-to-Edge and mount Compose UI
        enableEdgeToEdge()
        setContent {
            var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

            DisposableEffect(Unit) {
                val listener = FirebaseAuth.AuthStateListener { auth ->
                    currentUser = auth.currentUser
                }
                Firebase.auth.addAuthStateListener(listener)
                onDispose { Firebase.auth.removeAuthStateListener(listener) }
            }

            if (currentUser == null) {
                NiyalaSparkTheme(darkTheme = true) {
                    AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
                }
            } else {
                val user = currentUser!!
                val uid = user.uid
                val context = LocalContext.current.applicationContext
                key(uid) {
                    val sparkViewModel: SparkViewModel = viewModel(
                        key = uid,
                        factory = viewModelFactory {
                            initializer {
                                SparkViewModel(
                                    repository = SparkRepository(context),
                                    aiService = SparkAiService(),
                                    defaultDisplayName = user.displayName
                                )
                            }
                        }
                    )
                    SparkApp(
                        firebaseUser = user,
                        viewModel = sparkViewModel,
                        onSignedOut = { currentUser = Firebase.auth.currentUser }
                    )
                }
            }
        }
    }
}
