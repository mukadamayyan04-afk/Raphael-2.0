package com.raphael.ai

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.raphael.ai.data.*
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val vault = SecureKeyStore(this)
        setContent { RaphaelApp(vault) { url -> runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } } }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RaphaelApp(vault: SecureKeyStore, openUrl: (String) -> Unit) {
    val client = remember { ProviderClient() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val settings = remember { context.getSharedPreferences("raphael_provider_settings", android.content.Context.MODE_PRIVATE) }
    var tab by remember { mutableIntStateOf(0) }
    var configs by remember { mutableStateOf(Provider.entries.associateWith { p ->
        val hasKey = vault.get(p) != null
        ProviderConfig(
            enabled = settings.getBoolean(p.name + ".enabled", false),
            model = settings.getString(p.name + ".model", p.defaultModel) ?: p.defaultModel,
            hasKey = hasKey,
            status = settings.getString(p.name + ".status", if (hasKey) "Key saved — not tested" else "Not configured") ?: "Not configured",
            priority = settings.getInt(p.name + ".priority", p.ordinal),
            lastLatencyMs = if (settings.contains(p.name + ".latency")) settings.getLong(p.name + ".latency", 0L) else null,
            lastSuccess = settings.getString(p.name + ".lastSuccess", "Never") ?: "Never",
            lastError = settings.getString(p.name + ".lastError", "") ?: ""
        )
    }) }
    LaunchedEffect(configs) {
        val edit = settings.edit()
        configs.forEach { (provider, config) ->
            edit.putBoolean(provider.name + ".enabled", config.enabled)
            edit.putString(provider.name + ".model", config.model)
            edit.putInt(provider.name + ".priority", config.priority)
            edit.putString(provider.name + ".status", config.status)
            config.lastLatencyMs?.let { edit.putLong(provider.name + ".latency", it) } ?: edit.remove(provider.name + ".latency")
            edit.putString(provider.name + ".lastSuccess", config.lastSuccess)
            edit.putString(provider.name + ".lastError", config.lastError)
        }
        edit.apply()
    }
    var prompt by remember { mutableStateOf("") }
    var answer by remember { mutableStateOf("Raphael 2.0 is ready. Configure an AI provider to start.") }
    var busy by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(Provider.GEMINI) }
    var onlySelected by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }

    MaterialTheme(colorScheme = darkColorScheme(primary = androidx.compose.ui.graphics.Color(0xFFFF4D5A), secondary = androidx.compose.ui.graphics.Color(0xFFFFB86B), background = androidx.compose.ui.graphics.Color(0xFF090B10), surface = androidx.compose.ui.graphics.Color(0xFF151922))) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = { TopAppBar(navigationIcon = { Icon(painter = painterResource(R.drawable.ic_raphael_logo), contentDescription = "Raphael logo", modifier = Modifier.size(42.dp)) }, title = { Column { Text("RAPHAEL 2.0", style = MaterialTheme.typography.titleLarge); Text("AI CONTROL SYSTEM", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary) } }, colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)) },
            bottomBar = { NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                NavigationBarItem(selected = tab == 0, onClick = { tab = 0 }, icon = { Icon(Icons.Default.Chat, null) }, label = { Text("Chat") })
                NavigationBarItem(selected = tab == 1, onClick = { tab = 1 }, icon = { Icon(Icons.Default.Key, null) }, label = { Text("API Center") })
            } }
        ) { pad ->
            if (tab == 0) {
                Column(Modifier.fillMaxSize().padding(pad).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(20.dp)) {
                        Column(Modifier.padding(16.dp)) {
                            Text("AI ASSISTANT", color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.labelMedium)
                            Spacer(Modifier.height(8.dp)); Text(answer)
                            if (notice.isNotBlank()) { Spacer(Modifier.height(8.dp)); Text(notice, color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.bodySmall) }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Provider", modifier = Modifier.weight(1f))
                        var expanded by remember { mutableStateOf(false) }
                        ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
                            OutlinedTextField(value = selected.title, onValueChange = {}, readOnly = true, modifier = Modifier.menuAnchor().width(190.dp), trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) })
                            ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                                Provider.entries.forEach { p -> DropdownMenuItem(text = { Text(p.title) }, onClick = { selected = p; expanded = false }) }
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Provider-only mode (no fallback)", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                        Switch(checked = onlySelected, onCheckedChange = { onlySelected = it })
                    }
                    Spacer(Modifier.weight(1f))
                    OutlinedTextField(value = prompt, onValueChange = { prompt = it }, modifier = Modifier.fillMaxWidth(), placeholder = { Text("Message Raphael…") }, minLines = 2, maxLines = 5)
                    Button(onClick = {
                        val text = prompt.trim()
                        if (text.isEmpty() || busy) return@Button
                        busy = true; notice = "Sending…"
                        scope.launch {
                            // Automatic mode always respects the configured provider priority.
                            // The selected-provider-only switch is the explicit no-fallback path.
                            val candidates = providerCandidates(configs, selected, onlySelected)
                            var response: ProviderResult? = null
                            var used: Provider? = null
                            var last = if (candidates.isEmpty()) "Selected provider is disabled. Enable it in API Center." else "No enabled provider with a saved API key."
                            for (p in candidates) {
                                val key = vault.get(p) ?: continue
                                try {
                                    response = client.chat(p, key, configs[p]?.model.orEmpty(), text)
                                    used = p
                                    break
                                } catch (e: Exception) {
                                    last = p.title + ": " + (e.message ?: "Request failed")
                                    configs = configs + (p to (configs[p] ?: ProviderConfig(model = p.defaultModel)).copy(status = "Error", lastError = last))
                                    if (onlySelected) break
                                }
                            }
                            if (response != null && used != null) {
                                answer = response!!.text
                                val p = used!!
                                val old = configs[p] ?: ProviderConfig(model = p.defaultModel)
                                configs = configs + (p to old.copy(status = "Connected", lastLatencyMs = response!!.latencyMs, lastSuccess = "Just now", lastError = ""))
                                selected = p
                                notice = "Answered by ${p.title} • ${response!!.latencyMs} ms"
                            } else {
                                answer = last
                                notice = if (onlySelected) "Provider-only mode: fallback was not used." else "All eligible providers failed or had no saved key."
                            }
                            busy = false; prompt = ""
                        }
                    }, modifier = Modifier.fillMaxWidth(), enabled = !busy) {
                        if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else Icon(Icons.Default.Send, null)
                        Spacer(Modifier.width(8.dp)); Text(if (busy) "Working…" else "Send message")
                    }
                }
            } else {
                LazyColumn(Modifier.fillMaxSize().padding(pad).padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 24.dp, top = 8.dp)) {
                    item {
                        Text("PROVIDER CONTROL CENTER", style = MaterialTheme.typography.titleMedium)
                        Text("Independent keys, model IDs, validation and connection tests.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    items(Provider.entries.sortedBy { configs[it]?.priority ?: it.ordinal }, key = { it.name }) { provider ->
                        var keyText by remember(provider) { mutableStateOf("") }
                        var reveal by remember(provider) { mutableStateOf(false) }
                        var models by remember(provider) { mutableStateOf(emptyList<String>()) }
                        var modelMenu by remember(provider) { mutableStateOf(false) }
                        var working by remember(provider) { mutableStateOf(false) }
                        var slotName by remember(provider) { mutableStateOf(vault.activeName(provider) ?: "default") }
                        var activeSlot by remember(provider) { mutableStateOf(vault.activeName(provider).orEmpty()) }
                        var slots by remember(provider) { mutableStateOf(vault.listNamed(provider)) }
                        var slotMenu by remember(provider) { mutableStateOf(false) }
                        val config = configs[provider] ?: ProviderConfig(model = provider.defaultModel)
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(18.dp)) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Surface(shape = RoundedCornerShape(9.dp), color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)) {
                                                Text(provider.name.take(2), modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                                            }
                                            Text(provider.title, style = MaterialTheme.typography.titleMedium)
                                        }
                                        Text("Priority ${config.priority + 1} • ${if (config.hasKey) "Key saved" else "Key missing"} • ${vault.listNamed(provider).size} extra key slot(s)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(config.status, style = MaterialTheme.typography.labelSmall, color = if (config.lastError.isNotBlank()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary)
                                    }
                                    Switch(checked = config.enabled, onCheckedChange = { on -> configs = configs + (provider to config.copy(enabled = on, status = if (on) "Enabled" else "Disabled")) })
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(value = slotName, onValueChange = { slotName = it }, modifier = Modifier.weight(1f), singleLine = true, label = { Text("Key slot name") })
                                    Box {
                                        OutlinedButton(onClick = { slotMenu = true }) { Text("Slots (${slots.size})") }
                                        DropdownMenu(expanded = slotMenu, onDismissRequest = { slotMenu = false }) {
                                            slots.forEach { name -> DropdownMenuItem(text = { Text(name) }, onClick = {
                                                runCatching { vault.setActiveNamed(provider, name) }
                                                activeSlot = name; slotName = name; slotMenu = false
                                                configs = configs + (provider to config.copy(hasKey = vault.get(provider) != null, status = "Active key slot: $name"))
                                            }) }
                                        }
                                    }
                                }
                                if (activeSlot.isNotBlank()) {
                                    TextButton(onClick = {
                                        runCatching { vault.renameNamed(provider, activeSlot, slotName) }
                                            .onSuccess { activeSlot = vault.activeName(provider).orEmpty(); slots = vault.listNamed(provider); slotName = activeSlot; configs = configs + (provider to config.copy(status = "Key slot renamed to '$activeSlot'")) }
                                            .onFailure { configs = configs + (provider to config.copy(status = "Rename failed", lastError = it.message ?: "Could not rename slot")) }
                                    }, enabled = slotName.isNotBlank() && slotName != activeSlot) { Text("Rename active slot") }
                                }
                                OutlinedTextField(value = keyText, onValueChange = { keyText = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text(if (config.hasKey) "Replace key in selected slot" else "API key") }, visualTransformation = if (reveal) VisualTransformation.None else PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), trailingIcon = { IconButton(onClick = { reveal = !reveal }) { Icon(if (reveal) Icons.Default.VisibilityOff else Icons.Default.Visibility, "Show or hide key") } })
                                OutlinedTextField(value = config.model, onValueChange = { configs = configs + (provider to config.copy(model = it)) }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Selected model ID") }, placeholder = { Text("Load models or enter documented ID") })
                                Box {
                                    OutlinedButton(onClick = {
                                        val key = keyText.trim().ifBlank { vault.get(provider).orEmpty() }
                                        if (key.isBlank()) configs = configs + (provider to config.copy(status = "Add an API key first"))
                                        else {
                                            working = true
                                            scope.launch {
                                                val result = runCatching { client.validate(provider, key) }
                                                working = false
                                                if (result.isSuccess) {
                                                    models = result.getOrDefault(emptyList())
                                                    configs = configs + (provider to config.copy(hasKey = vault.get(provider) != null, status = if (keyText.isNotBlank()) "Key accepted • not saved • ${models.size} model(s) available" else "Key accepted • ${models.size} model(s) available", lastError = ""))
                                                    if (models.isNotEmpty()) modelMenu = true
                                                } else {
                                                    val error = result.exceptionOrNull()?.message ?: "Validation failed"
                                                    configs = configs + (provider to config.copy(status = "Validation failed", lastError = error))
                                                }
                                            }
                                        }
                                    }, enabled = !working && provider.modelsUrl != null) { Text(if (working) "Checking…" else "Validate key / Load models") }
                                    DropdownMenu(expanded = modelMenu, onDismissRequest = { modelMenu = false }) {
                                        models.take(60).forEach { id ->
                                            DropdownMenuItem(text = { Text(id) }, onClick = {
                                                configs = configs + (provider to config.copy(model = id))
                                                modelMenu = false
                                            })
                                        }
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Button(onClick = {
                                        if (keyText.isNotBlank()) {
                                            runCatching { vault.saveNamed(provider, slotName, keyText.trim()) }
                                                .onSuccess {
                                                    keyText = ""; activeSlot = vault.activeName(provider).orEmpty(); slots = vault.listNamed(provider); slotName = activeSlot
                                                    configs = configs + (provider to config.copy(hasKey = true, status = "Key saved in '$activeSlot' — validate before use", lastError = ""))
                                                }
                                                .onFailure { configs = configs + (provider to config.copy(status = "Could not save key slot", lastError = it.message ?: "Invalid slot name")) }
                                        }
                                    }, enabled = keyText.isNotBlank(), modifier = Modifier.weight(1f)) { Text("Save key slot") }
                                    OutlinedButton(onClick = {
                                        val key = keyText.trim().ifBlank { vault.get(provider).orEmpty() }
                                        if (key.isBlank()) configs = configs + (provider to config.copy(status = "Add an API key first"))
                                        else {
                                            working = true
                                            scope.launch {
                                                val result = runCatching { client.test(provider, key, config.model) }
                                                working = false
                                                if (result.isSuccess) {
                                                    val latency = result.getOrThrow().latencyMs
                                                    if (keyText.isNotBlank()) {
                                                        vault.saveNamed(provider, slotName, keyText.trim()); keyText = ""
                                                        activeSlot = vault.activeName(provider).orEmpty(); slots = vault.listNamed(provider); slotName = activeSlot
                                                    }
                                                    configs = configs + (provider to config.copy(hasKey = true, status = "Connected • ${latency} ms", lastLatencyMs = latency, lastSuccess = "Just now", lastError = ""))
                                                } else {
                                                    val error = result.exceptionOrNull()?.message ?: "Connection failed"
                                                    configs = configs + (provider to config.copy(status = "Connection failed", lastError = error))
                                                }
                                            }
                                        }
                                    }, enabled = !working, modifier = Modifier.weight(1f)) { Text("Test connection") }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(onClick = { openUrl(provider.keyPage) }) { Text("Get API Key ↗") }
                                    Spacer(Modifier.weight(1f))
                                    TextButton(onClick = {
                                        if (activeSlot.isNotBlank()) {
                                            vault.deleteNamed(provider, activeSlot)
                                            slots = vault.listNamed(provider)
                                            if (slots.isNotEmpty()) {
                                                vault.setActiveNamed(provider, slots.first())
                                                activeSlot = slots.first()
                                            } else activeSlot = vault.activeName(provider).orEmpty()
                                            slotName = activeSlot.ifBlank { "default" }
                                        } else {
                                            vault.deleteLegacy(provider)
                                        }
                                        configs = configs + (provider to config.copy(hasKey = vault.get(provider) != null, enabled = false, status = "Selected key slot deleted", lastError = ""))
                                        keyText = ""
                                    }) { Text("Delete selected key", color = MaterialTheme.colorScheme.error) }
                                }
                                Text("Active slot: ${activeSlot.ifBlank { "Legacy default / none" }}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("Last success: ${config.lastSuccess} • Latency: ${config.lastLatencyMs?.let { "${it} ms" } ?: "—"}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(if (provider.modelsUrl == null) "Key validation: use Test connection (no documented model-list endpoint)" else "Model-list validation: available", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("Streaming API availability: provider/model dependent • Raphael chat UI: non-streaming", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                TextButton(onClick = { openUrl(provider.docsPage) }) { Text("Official documentation ↗") }
                                if (config.lastError.isNotBlank()) Text("Last error: ${config.lastError}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Change priority", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                                    IconButton(onClick = {
                                        val ordered = Provider.entries.sortedBy { configs[it]?.priority ?: it.ordinal }
                                        val index = ordered.indexOf(provider)
                                        if (index > 0) {
                                            val other = ordered[index - 1]
                                            val a = configs[provider] ?: config
                                            val b = configs[other] ?: ProviderConfig(model = other.defaultModel)
                                            configs = configs + (provider to a.copy(priority = b.priority)) + (other to b.copy(priority = a.priority))
                                        }
                                    }) { Icon(Icons.Default.KeyboardArrowUp, "Move provider up") }
                                    IconButton(onClick = {
                                        val ordered = Provider.entries.sortedBy { configs[it]?.priority ?: it.ordinal }
                                        val index = ordered.indexOf(provider)
                                        if (index in 0 until ordered.lastIndex) {
                                            val other = ordered[index + 1]
                                            val a = configs[provider] ?: config
                                            val b = configs[other] ?: ProviderConfig(model = other.defaultModel)
                                            configs = configs + (provider to a.copy(priority = b.priority)) + (other to b.copy(priority = a.priority))
                                        }
                                    }) { Icon(Icons.Default.KeyboardArrowDown, "Move provider down") }
                                }
                            }
                        }
                    }
                    item { Text("Default order: Gemini → OpenAI → OpenRouter → Groq → Claude → Mistral → DeepSeek → Perplexity → Hugging Face → Apinex", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
        }
    }
}
