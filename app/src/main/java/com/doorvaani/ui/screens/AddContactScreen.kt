package com.doorvaani.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.doorvaani.R
import com.doorvaani.domain.model.Contact
import com.doorvaani.domain.repository.FakeContactRepository
import com.doorvaani.platform.DeviceContactsWriter
import com.doorvaani.ui.components.ArchitecturalCard
import com.doorvaani.utils.PhoneNumbers

@Composable
fun AddContactScreen(
    initialNumber: String = "",
    onSaved: (Contact) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf(initialNumber) }
    var role by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val invalidMessage = stringResource(R.string.invalid_contact)
    val context = LocalContext.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(stringResource(R.string.add_contact_title), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
        ArchitecturalCard(modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(stringResource(R.string.contact_name)) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text(stringResource(R.string.mobile)) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(value = role, onValueChange = { role = it }, label = { Text(stringResource(R.string.contact_role)) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text(stringResource(R.string.notes)) }, modifier = Modifier.fillMaxWidth())
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.cancel))
            }
            Button(
                onClick = {
                    if (name.isBlank() || !PhoneNumbers.isValidForCall(phone)) {
                        error = invalidMessage
                    } else {
                        val deviceSaved = DeviceContactsWriter.save(context, name, phone, notes)
                        val saved = deviceSaved ?: FakeContactRepository.addContact(name, phone, role, notes)
                        onSaved(saved)
                    }
                },
                modifier = Modifier.weight(1f)
            ) {
                Text(stringResource(R.string.save_contact))
            }
        }
    }
}
