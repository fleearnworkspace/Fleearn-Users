package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.core.audio.AudioPlayerManager
import com.example.core.crypto.E2ECryptoManager
import com.example.core.security.AppTamperGuard
import com.example.data.remote.NetworkModule
import com.example.ui.navigation.FleearnAppRoot
import com.example.ui.theme.FleearnTheme

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        E2ECryptoManager.init(applicationContext)
        val initialIntegrity = AppTamperGuard.verifyRuntimeIntegrity(applicationContext)
        if (initialIntegrity.isCompromised) {
            NetworkModule.currentBearerToken = null
        }

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        setContent {
            var integrityState by remember { mutableStateOf(initialIntegrity) }

            DisposableEffect(this) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_RESUME -> {
                            val check = AppTamperGuard.verifyRuntimeIntegrity(applicationContext)
                            integrityState = check
                            if (check.isCompromised) {
                                NetworkModule.currentBearerToken = null
                                AudioPlayerManager.onAppBackgrounded()
                            } else {
                                AudioPlayerManager.onAppForegrounded(applicationContext)
                            }
                        }
                        Lifecycle.Event.ON_PAUSE -> AudioPlayerManager.onAppBackgrounded()
                        else -> Unit
                    }
                }
                lifecycle.addObserver(observer)
                onDispose { lifecycle.removeObserver(observer) }
            }

            if (integrityState.isCompromised) {
                FleearnTheme {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 420.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Security,
                                        contentDescription = "Security Integrity Alert",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(44.dp)
                                    )
                                    Text(
                                        text = "Security Alert",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Unauthorized modification, debugger, or hooking tool detected. For your account security, this app cannot continue.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        textAlign = TextAlign.Center,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Button(
                                        onClick = { finishAndRemoveTask() },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("security_exit_btn")
                                    ) {
                                        Text("Close App")
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                FleearnAppRoot()
            }
        }
    }
}
