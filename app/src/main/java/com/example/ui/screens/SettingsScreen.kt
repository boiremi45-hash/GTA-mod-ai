package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.data.local.SettingsStore
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen() {
    val context = LocalContext.current
    val store = remember { SettingsStore(context) }
    val scope = rememberCoroutineScope()
    val savedKey by store.openRouterKey.collectAsState(initial = "")
    var keyText by remember(savedKey) { mutableStateOf(savedKey) }
    var savedMessage by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineMedium)
        Text("OpenRouter API Key", style = MaterialTheme.typography.titleMedium)
        Text(
            "Get a free key from openrouter.ai/keys. The key is stored locally on this device only.",
            style = MaterialTheme.typography.bodySmall
        )
        OutlinedTextField(
            value = keyText,
            onValueChange = { keyText = it },
            label = { Text("sk-or-v1-...") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        Button(
            onClick = {
                scope.launch {
                    store.saveOpenRouterKey(keyText.trim())
                    savedMessage = if (keyText.isBlank()) "Key cleared. Offline mode enabled." else "Key saved. Restart AI Forge to use real AI generation."
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Save Key")
        }
        if (savedMessage.isNotEmpty()) {
            Text(savedMessage, color = MaterialTheme.colorScheme.primary)
        }
        Text("Model: google/gemini-2.0-flash-001 (via OpenRouter)", style = MaterialTheme.typography.bodySmall)
        Text("If no key is set, the app uses Offline mode.", style = MaterialTheme.typography.bodySmall)
    }
}
