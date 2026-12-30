package com.doorvaani.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.doorvaani.R
import com.doorvaani.domain.CallLogFormatter
import com.doorvaani.domain.model.CallDirection
import com.doorvaani.domain.model.RecentCall
import com.doorvaani.domain.model.RecentsFilter
import com.doorvaani.ui.components.ArchitecturalCard
import com.doorvaani.utils.PhoneFormatter

@Composable
fun RecentsScreen(
    recentCalls: List<RecentCall>,
    onCall: (String) -> Unit,
    onOpenDialPad: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var filter by remember { mutableStateOf(RecentsFilter.ALL) }
    val filtered = remember(recentCalls, filter) {
        recentCalls.filter { call ->
            when (filter) {
                RecentsFilter.ALL -> true
                RecentsFilter.MISSED -> call.direction == CallDirection.MISSED
                RecentsFilter.INCOMING -> call.direction == CallDirection.INCOMING
                RecentsFilter.OUTGOING -> call.direction == CallDirection.OUTGOING
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(stringResource(R.string.recents), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RecentsFilter.entries.forEach { option ->
                FilterChip(
                    selected = filter == option,
                    onClick = { filter = option },
                    label = {
                        Text(
                            when (option) {
                                RecentsFilter.ALL -> stringResource(R.string.filter_all)
                                RecentsFilter.MISSED -> stringResource(R.string.missed)
                                RecentsFilter.INCOMING -> stringResource(R.string.incoming)
                                RecentsFilter.OUTGOING -> stringResource(R.string.outgoing)
                            }
                        )
                    }
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        if (filtered.isEmpty()) {
            ArchitecturalCard(modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.no_recents))
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filtered, key = { it.id }) { recent ->
                    ArchitecturalCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onOpenDialPad(recent.phone) }
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.weight(1f)) {
                                Text(recent.displayName, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${CallLogFormatter.relativeDayLabel(recent.timestamp)} • ${PhoneFormatter.format(recent.phone)} • ${CallLogFormatter.formatDuration(recent.durationSeconds)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { onCall(recent.phone) }) {
                                Icon(Icons.Filled.Call, contentDescription = stringResource(R.string.call))
                            }
                        }
                    }
                }
            }
        }
    }
}
