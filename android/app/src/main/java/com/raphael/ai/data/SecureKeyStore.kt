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

/** API-key values are AES-GCM encrypted; the AES key never leaves Android Keystore. */
class SecureKeyStore(context: Context) {
    private val prefs = context.getSharedPreferences("raphael_secure_v1", Context.MODE_PRIVATE)
    private val activePrefs = context.getSharedPreferences("raphael_active_key_slots_v1", Context.MODE_PRIVATE)
    private val alias = "raphael.api.keys.v1"

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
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

    private fun normalizedName(name: String): String {
        val normalized = name.trim().lowercase().replace(Regex("[^a-z0-9_-]+"), "_").trim('_')
        require(normalized.isNotBlank()) { "Key slot name must contain letters or numbers" }
        return normalized.take(40)
    }

    private fun slot(provider: Provider, name: String) = provider.name + ".slot." + normalizedName(name)
    private fun activeSlotKey(provider: Provider) = provider.name + ".active"

    fun saveNamed(provider: Provider, name: String, value: String) {
        require(value.isNotBlank()) { "API key cannot be empty" }
        val normalized = normalizedName(name)
        prefs.edit().putString(slot(provider, normalized), encrypt(value.trim())).apply()
        setActiveNamed(provider, normalized)
    }

    fun getNamed(provider: Provider, name: String): String? =
        prefs.getString(slot(provider, name), null)?.let(::decrypt)

    fun listNamed(provider: Provider): List<String> = prefs.all.keys
        .filter { it.startsWith(provider.name + ".slot.") }
        .map { it.removePrefix(provider.name + ".slot.") }
        .sorted()

    fun activeName(provider: Provider): String? = activePrefs.getString(activeSlotKey(provider), null)

    fun setActiveNamed(provider: Provider, name: String) {
        val normalized = normalizedName(name)
        require(getNamed(provider, normalized) != null) { "That key slot does not exist or cannot be decrypted" }
        activePrefs.edit().putString(activeSlotKey(provider), normalized).apply()
    }

    fun renameNamed(provider: Provider, oldName: String, newName: String) {
        val oldSlot = slot(provider, oldName)
        val newSlot = slot(provider, newName)
        if (oldSlot == newSlot) return
        val encrypted = prefs.getString(oldSlot, null) ?: error("Key slot not found")
        require(oldSlot == newSlot || !prefs.contains(newSlot)) { "A key slot with that name already exists" }
        prefs.edit().putString(newSlot, encrypted).remove(oldSlot).apply()
        if (activeName(provider) == normalizedName(oldName)) activePrefs.edit().putString(activeSlotKey(provider), normalizedName(newName)).apply()
    }

    fun deleteNamed(provider: Provider, name: String) {
        val normalized = normalizedName(name)
        prefs.edit().remove(slot(provider, normalized)).apply()
        if (activeName(provider) == normalized) activePrefs.edit().remove(activeSlotKey(provider)).apply()
    }

    /** Legacy default-key methods remain for safe migration from earlier Raphael builds. */
    fun save(provider: Provider, value: String) {
        require(value.isNotBlank()) { "API key cannot be empty" }
        prefs.edit().putString(provider.name, encrypt(value.trim())).apply()
    }

    fun get(provider: Provider): String? {
        val active = activeName(provider)
        if (active != null) getNamed(provider, active)?.let { return it }
        return prefs.getString(provider.name, null)?.let(::decrypt)
    }

    fun deleteLegacy(provider: Provider) { prefs.edit().remove(provider.name).apply() }

    fun delete(provider: Provider) {
        val editor = prefs.edit().remove(provider.name)
        listNamed(provider).forEach { editor.remove(slot(provider, it)) }
        editor.apply()
        activePrefs.edit().remove(activeSlotKey(provider)).apply()
    }
}
