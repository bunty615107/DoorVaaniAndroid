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
import com.doorvaani.domain.repository.FakeContactRepository
import com.doorvaani.domain.repository.FakePreferencesRepository
import com.doorvaani.domain.repository.FakeRecentsRepository
import com.doorvaani.domain.repository.FakeVaultRepository
import com.doorvaani.navigation.DoorVaaniNavHost
import com.doorvaani.platform.VivoCallRecordingImporter
import com.doorvaani.ui.theme.DoorVaaniTheme
import com.doorvaani.utils.PhoneNumbers
import kotlinx.coroutines.flow.collectLatest

/**
 * DoorVaani root activity. Loads persisted preferences and vault before composing UI.
 * Edge-to-edge is required on Android 16+ / OriginOS 7.
 */
class MainActivity : ComponentActivity() {
    private var incomingNumber by mutableStateOf("")
    private var showInCall by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        FakePreferencesRepository.init(applicationContext)
        FakeVaultRepository.initWithContext(applicationContext)
        incomingNumber = intent.getStringExtra(EXTRA_INCOMING_NUMBER).orEmpty()
            .ifBlank { extractDialNumber(intent) }
        showInCall = intent.getBooleanExtra(EXTRA_SHOW_IN_CALL, false)
        val dialNumber = extractDialNumber(intent)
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
                        startInSplash = dialNumber.isBlank() && incomingNumber.isBlank() && !showInCall,
                        initialDialNumber = dialNumber,
                        incomingNumber = incomingNumber,
                        showInCall = showInCall
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        incomingNumber = intent.getStringExtra(EXTRA_INCOMING_NUMBER).orEmpty()
        showInCall = intent.getBooleanExtra(EXTRA_SHOW_IN_CALL, false)
    }

    override fun onResume() {
        super.onResume()
        FakeContactRepository.refreshDeviceContacts(applicationContext)
        FakeRecentsRepository.refreshFromDevice(applicationContext)
        VivoCallRecordingImporter.importAvailable(applicationContext)
    }

    private fun systemReduceMotion(): Boolean {
        return try {
            Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        } catch (_: Exception) {
            false
        }
    }

    companion object {
        const val EXTRA_INCOMING_NUMBER = "doorvaani.incoming_number"
        const val EXTRA_SHOW_IN_CALL = "doorvaani.show_in_call"

        fun extractDialNumber(intent: Intent?): String {
            val data = intent?.data ?: return ""
            if (data.scheme != "tel") return ""
            return PhoneNumbers.sanitize(data.schemeSpecificPart.orEmpty())
        }
    }
}
