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
    var tab by remember { mutableIntStateOf(0) }
    var configs by remember { mutableStateOf(Provider.entries.associateWith { p ->
        val saved = context.getSharedPreferences("raphael_provider_settings", android.content.Context.MODE_PRIVATE)
        val hasKey = vault.get(p) != null
        ProviderConfig(
            enabled = saved.getBoolean(p.name + ".enabled", false),
            model = saved.getString(p.name + ".model", p.defaultModel) ?: p.defaultModel,
            hasKey = hasKey,
            status = if (hasKey) "Key saved — not tested" else "Not configured"
        )
    }) }
    LaunchedEffect(configs) {
        val saved = context.getSharedPreferences("raphael_provider_settings", android.content.Context.MODE_PRIVATE).edit()
        configs.forEach { (provider, config) ->
            saved.putBoolean(provider.name + ".enabled", config.enabled)
            saved.putString(provider.name + ".model", config.model)
        }
        saved.apply()
    }
    var prompt by remember { mutableStateOf("") }
    var answer by remember { mutableStateOf("Raphael 2.0 is ready. Configure an AI provider to start.") }
    var busy by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(Provider.GEMINI) }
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
                        Text("Route through", modifier = Modifier.weight(1f))
                        var expanded by remember { mutableStateOf(false) }
                        ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
                            OutlinedTextField(value = selected.title, onValueChange = {}, readOnly = true, modifier = Modifier.menuAnchor().width(190.dp), trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) })
                            ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                                Provider.entries.forEach { p -> DropdownMenuItem(text = { Text(p.title) }, onClick = { selected = p; expanded = false }) }
                            }
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    OutlinedTextField(value = prompt, onValueChange = { prompt = it }, modifier = Modifier.fillMaxWidth(), placeholder = { Text("Message Raphael…") }, minLines = 2, maxLines = 5)
                    Button(onClick = {
                        val text = prompt.trim()
                        if (text.isEmpty() || busy) return@Button
                        busy = true; notice = "Sending…"
                        scope.launch {
                            val candidates = if (configs[selected]?.enabled == true) listOf(selected) + Provider.entries.filter { it != selected && configs[it]?.enabled == true } else Provider.entries.filter { configs[it]?.enabled == true }
                            var result: String? = null
                            var last = "No enabled provider with a saved API key. Open API Center."
                            for (p in candidates) {
                                val key = vault.get(p) ?: continue
                                try {
                                    result = client.chat(p, key, configs[p]?.model.orEmpty(), text)
                                    selected = p; notice = "Answered by " + p.title; break
                                } catch (e: Exception) { last = p.title + ": " + (e.message ?: "Request failed") }
                            }
                            answer = result ?: last; busy = false; prompt = ""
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
                        Text("Each provider has its own key, model and connection test.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    items(Provider.entries.toList(), key = { it.name }) { provider ->
                        var keyText by remember(provider) { mutableStateOf("") }
                        var reveal by remember(provider) { mutableStateOf(false) }
                        val config = configs[provider] ?: ProviderConfig(model = provider.defaultModel)
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(18.dp)) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(provider.title, style = MaterialTheme.typography.titleMedium)
                                        Text(config.status, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Switch(checked = config.enabled, onCheckedChange = { on -> configs = configs + (provider to config.copy(enabled = on, status = if (on) config.status else "Disabled")) })
                                }
                                OutlinedTextField(value = keyText, onValueChange = { keyText = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text(if (config.hasKey) "Replace saved API key" else "API key") }, visualTransformation = if (reveal) VisualTransformation.None else PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), trailingIcon = { IconButton(onClick = { reveal = !reveal }) { Icon(if (reveal) Icons.Default.VisibilityOff else Icons.Default.Visibility, "Show or hide key") } })
                                OutlinedTextField(value = config.model, onValueChange = { configs = configs + (provider to config.copy(model = it)) }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Model ID") }, placeholder = { Text("Enter model ID") })
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Button(onClick = {
                                        if (keyText.isNotBlank()) {
                                            vault.save(provider, keyText.trim()); keyText = ""
                                            configs = configs + (provider to config.copy(hasKey = true, status = "Key saved — not tested"))
                                        }
                                    }, enabled = keyText.isNotBlank(), modifier = Modifier.weight(1f)) { Text("Save key") }
                                    OutlinedButton(onClick = {
                                        val key = vault.get(provider) ?: keyText.trim()
                                        if (key.isBlank()) configs = configs + (provider to config.copy(status = "Add an API key first"))
                                        else {
                                            configs = configs + (provider to config.copy(status = "Testing…"))
                                            scope.launch {
                                                val state = runCatching { client.test(provider, key) }
                                                if (state.isSuccess && keyText.isNotBlank()) { vault.save(provider, keyText.trim()); keyText = "" }
                                                configs = configs + (provider to config.copy(hasKey = vault.get(provider) != null, status = state.getOrElse { "Error: " + (it.message ?: "Connection failed") }))
                                            }
                                        }
                                    }, modifier = Modifier.weight(1f)) { Text("Test") }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(onClick = { openUrl(provider.keyPage) }) { Text("Get API Key ↗") }
                                    Spacer(Modifier.weight(1f))
                                    TextButton(onClick = { vault.delete(provider); configs = configs + (provider to config.copy(hasKey = false, enabled = false, status = "Key deleted")); keyText = "" }) { Text("Delete key", color = MaterialTheme.colorScheme.error) }
                                }
                            }
                        }
                    }
                    item { Text("Routing order: Gemini → OpenAI → OpenRouter → Groq → Claude → Mistral → DeepSeek → Perplexity → Hugging Face → Apinex", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
        }
    }
}
