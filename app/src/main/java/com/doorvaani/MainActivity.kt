package com.doorvaani

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.doorvaani.domain.repository.FakePreferencesRepository
import com.doorvaani.domain.repository.FakeVaultRepository
import com.doorvaani.navigation.DoorVaaniNavHost
import com.doorvaani.ui.theme.DoorVaaniTheme
import com.doorvaani.utils.PhoneNumbers
import kotlinx.coroutines.flow.collectLatest

/**
 * DoorVaani root activity. Loads persisted preferences and vault before composing UI.
 * Edge-to-edge is required on Android 16+ / OriginOS 7.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        FakePreferencesRepository.init(applicationContext)
        FakeVaultRepository.initWithContext(applicationContext)
        val incomingNumber = extractDialNumber(intent)
        setContent {
            var useSangam by remember { mutableStateOf(FakePreferencesRepository.current().themeIsSangam) }
            val reduceMotion = remember { systemReduceMotion() }

            LaunchedEffect(Unit) {
                FakePreferencesRepository.preferences.collectLatest { prefs ->
                    useSangam = prefs.themeIsSangam
                }
            }

            DoorVaaniTheme(useSangam = useSangam, reduceMotion = reduceMotion) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    DoorVaaniNavHost(
                        startInSplash = incomingNumber.isBlank(),
                        initialDialNumber = incomingNumber
                    )
                }
            }
        }
    }

    private fun systemReduceMotion(): Boolean {
        return try {
            Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        } catch (_: Exception) {
            false
        }
    }

    companion object {
        fun extractDialNumber(intent: Intent?): String {
            val data = intent?.data ?: return ""
            if (data.scheme != "tel") return ""
            return PhoneNumbers.sanitize(data.schemeSpecificPart.orEmpty())
        }
    }
}
