package com.raphael.ai.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** AES-GCM key material is generated and retained by AndroidKeyStore; plaintext API keys are never persisted. */
class SecureKeyStore(context: Context) {
    private val prefs = context.getSharedPreferences("raphael_secure_v1", Context.MODE_PRIVATE)
    private val alias = "raphael.api.keys.v1"
    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setRandomizedEncryptionRequired(true).build())
        return gen.generateKey()
    }
    private fun encrypt(value: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()) }
        val encrypted = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + ":" + Base64.encodeToString(encrypted, Base64.NO_WRAP)
    }
    private fun decrypt(raw: String): String? = runCatching {
        val parts = raw.split(":", limit = 2)
        require(parts.size == 2) { "Invalid encrypted key record" }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, Base64.decode(parts[0], Base64.NO_WRAP)))
        String(cipher.doFinal(Base64.decode(parts[1], Base64.NO_WRAP)), Charsets.UTF_8)
    }.getOrNull()
    private fun slot(provider: Provider, name: String) = provider.name + "." + name.trim().lowercase().replace(Regex("[^a-z0-9_-]"), "_")
    fun saveNamed(provider: Provider, name: String, value: String) {
        require(name.isNotBlank()) { "Key name cannot be empty" }
        require(value.isNotBlank()) { "API key cannot be empty" }
        prefs.edit().putString(slot(provider, name), encrypt(value)).apply()
    }
    fun getNamed(provider: Provider, name: String): String? = prefs.getString(slot(provider, name), null)?.let(::decrypt)
    fun listNamed(provider: Provider): List<String> = prefs.all.keys
        .filter { it.startsWith(provider.name + ".") }
        .map { it.removePrefix(provider.name + ".") }
        .sorted()
    fun deleteNamed(provider: Provider, name: String) { prefs.edit().remove(slot(provider, name)).apply() }
    fun save(provider: Provider, value: String) {
        require(value.isNotBlank()) { "API key cannot be empty" }
        prefs.edit().putString(provider.name, encrypt(value)).apply()
    }
    fun get(provider: Provider): String? = prefs.getString(provider.name, null)?.let(::decrypt)
    fun delete(provider: Provider) { prefs.edit().remove(provider.name).apply() }
}
