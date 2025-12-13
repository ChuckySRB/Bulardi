package com.github.chuckysrb.bulardi.services.settings

import com.intellij.credentialStore.CredentialAttributes
import com.intellij.ide.passwordSafe.PasswordSafe

class ApiKeyStore {
    private val attrs = CredentialAttributes("com.yourorg.sessionbuddy.openai.apikey")

    fun get(): String? = PasswordSafe.instance.getPassword(attrs)?.takeIf { it.isNotBlank() }

    fun set(key: String?) {
        val cleaned = key?.trim().orEmpty()
        if (cleaned.isBlank()) {
            PasswordSafe.instance.setPassword(attrs, null)
        } else {
            PasswordSafe.instance.setPassword(attrs, cleaned)
        }
    }
}
