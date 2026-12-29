package com.doorvaani

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.doorvaani.domain.repository.FakePreferencesRepository
import com.doorvaani.domain.repository.FakeVaultRepository
import com.doorvaani.navigation.DoorVaaniNavHost
import com.doorvaani.ui.theme.DoorVaaniTheme
import kotlinx.coroutines.flow.collectLatest

/**
 * DoorVaani root activity. Loads persisted preferences and vault before composing UI.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        FakePreferencesRepository.init(applicationContext)
        FakeVaultRepository.initWithContext(applicationContext)
        setContent {
            var useSangam by remember { mutableStateOf(FakePreferencesRepository.current().themeIsSangam) }

            LaunchedEffect(Unit) {
                FakePreferencesRepository.preferences.collectLatest { prefs ->
                    useSangam = prefs.themeIsSangam
                }
            }

            DoorVaaniTheme(useSangam = useSangam) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    DoorVaaniNavHost(startInSplash = true)
                }
            }
        }
    }
}
