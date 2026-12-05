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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AppearancePreferences
import com.example.data.InnkeeperAiRepository
import com.example.data.InnkeeperLocalDatabase
import com.example.data.InnkeeperOperationsRepository
import com.example.data.InnkeeperRepository
import com.example.data.configureAppCheck
import com.example.services.BluetoothPrinterManager
import com.example.ui.InnkeeperApp
import com.example.ui.auth.AuthScreen
import com.example.ui.theme.AppearanceMode
import com.example.ui.theme.InnkeeperTheme
import com.example.viewmodel.InnkeeperViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Must configure App Check before any Firebase SDK or UI initialization
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        val appContext = applicationContext
        val prefs = AppearancePreferences(appContext)
        val localDb = InnkeeperLocalDatabase.getInstance(appContext)
        val printerManager = BluetoothPrinterManager(appContext)

        setContent {
            val appearanceMode by prefs.appearanceMode.collectAsStateWithLifecycle(
                initialValue = AppearanceMode.SYSTEM
            )
            val appScope = rememberCoroutineScope()

            var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
            DisposableEffect(Unit) {
                val listener = FirebaseAuth.AuthStateListener { auth ->
                    currentUser = auth.currentUser
                }
                Firebase.auth.addAuthStateListener(listener)
                onDispose {
                    Firebase.auth.removeAuthStateListener(listener)
                }
            }

            InnkeeperTheme(appearanceMode = appearanceMode) {
                val user = currentUser
                if (user == null) {
                    AuthScreen(
                        appearanceMode = appearanceMode,
                        onSelectAppearance = { mode ->
                            appScope.launch { prefs.setAppearanceMode(mode) }
                        },
                        onAuthSuccess = {
                            currentUser = Firebase.auth.currentUser
                        }
                    )
                } else {
                    key(user.uid) {
                        val vm: InnkeeperViewModel = viewModel(
                            key = user.uid,
                            factory = viewModelFactory {
                                initializer {
                                    val coreRepo = InnkeeperRepository(appContext)
                                    val opsRepo = InnkeeperOperationsRepository(coreRepo)
                                    val aiRepo = InnkeeperAiRepository()
                                    InnkeeperViewModel(
                                        coreRepo = coreRepo,
                                        opsRepo = opsRepo,
                                        aiRepo = aiRepo,
                                        prefs = prefs,
                                        offlineDao = localDb.offlineQueueDao(),
                                        printerManager = printerManager,
                                        currentUserId = user.uid
                                    )
                                }
                            }
                        )
                        InnkeeperApp(
                            viewModel = vm,
                            appearanceMode = appearanceMode,
                            userEmail = user.email ?: user.displayName ?: "Authenticated Operator"
                        )
                    }
                }
            }
        }
    }
}
