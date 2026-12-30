package com.doorvaani.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.doorvaani.R
import com.doorvaani.domain.repository.FakeContactRepository
import com.doorvaani.domain.repository.FakeRecentsRepository
import com.doorvaani.ui.components.ArchitecturalCard
import com.doorvaani.ui.components.ShaderBackground
import com.doorvaani.ui.theme.LocalDoorVaaniTheme
import com.doorvaani.utils.PhoneFormatter
import com.doorvaani.utils.PhoneNumbers

/**
 * Contact details bound to the selected contact id.
 */
@Composable
fun ContactDetailScreen(
    contactId: String,
    onCall: (String) -> Unit = {},
    onMessage: (String) -> Unit = {},
    onBack: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isSangam = LocalDoorVaaniTheme.current == "Sangam"
    val context = LocalContext.current
    val contacts by FakeContactRepository.contacts.collectAsState(initial = FakeContactRepository.getAllContacts())
    var deviceEpoch by remember { mutableIntStateOf(0) }
    LaunchedEffect(contactId) {
        FakeContactRepository.refreshDeviceContacts(context)
        FakeRecentsRepository.refreshFromDevice(context)
        deviceEpoch++
    }
    val contact = remember(contactId, contacts, deviceEpoch) {
        contacts.firstOrNull { it.id == contactId } ?: FakeContactRepository.getById(contactId)
    }
    val recents = FakeRecentsRepository.getRecentCalls(50).filter {
        contact != null && PhoneNumbers.matches(it.phone, contact.phone)
    }
    val completed = recents.filter { it.durationSeconds > 0 }
    val avg = if (completed.isEmpty()) 0 else completed.map { it.durationSeconds }.average().toInt()

    Box(modifier = modifier.fillMaxSize()) {
        ShaderBackground(isSangam = isSangam, opacity = 0.04f)

        if (contact == null) {
            Column(
                modifier = Modifier.fillMaxSize().padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(stringResource(R.string.contact_missing), style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(12.dp))
                Button(onClick = onBack) { Text(stringResource(R.string.back)) }
            }
            return@Box
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(24.dp))
            TextButton(onClick = onBack, modifier = Modifier.align(Alignment.Start)) {
                Text(stringResource(R.string.back))
            }

            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.size(120.dp)
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Text(contact.avatarInitial, style = MaterialTheme.typography.displayMedium)
                }
            }

            Spacer(Modifier.height(16.dp))

            Text(contact.name, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.SemiBold)
            Text(
                stringResource(R.string.mobile) + " • " + PhoneFormatter.format(contact.phone),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (contact.role.isNotBlank()) {
                Text(contact.role, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Spacer(Modifier.height(24.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = { onCall(contact.phone) }) {
                    Icon(Icons.Filled.Call, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.call))
                }
                OutlinedButton(onClick = { onMessage(contact.phone) }) {
                    Icon(Icons.AutoMirrored.Filled.Message, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.message))
                }
                OutlinedButton(onClick = { FakeContactRepository.toggleFavorite(contact.id) }) {
                    Icon(
                        if (contact.isFavorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                        contentDescription = stringResource(R.string.favorite)
                    )
                }
            }

            Spacer(Modifier.height(24.dp))

            ArchitecturalCard(modifier = Modifier.fillMaxWidth(), showTopAccent = true) {
                Text(stringResource(R.string.call_stats), style = MaterialTheme.typography.titleMedium)
                Text("${recents.size} calls • Avg duration: ${avg / 60}m ${avg % 60}s")
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(R.string.notes) + ": " + contact.notes.ifBlank { stringResource(R.string.no_notes) },
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Spacer(Modifier.height(12.dp))

            ArchitecturalCard(modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.saved_mantra), style = MaterialTheme.typography.titleMedium)
                Text(contact.savedMantra.ifBlank { stringResource(R.string.no_mantra) })
            }
        }
    }
}
