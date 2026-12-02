package com.ceexplorer.browser.data

import android.content.Context
import com.ceexplorer.browser.security.vaultPrefs
import org.json.JSONArray
import org.json.JSONObject

/** Lightweight JSON persistence for the autofill vault, backed by an encrypted SharedPreferences file. */
class VaultRepository(context: Context) {

    private val prefs = vaultPrefs(context)

    fun loadPasswords(): List<PasswordEntry> {
        val array = JSONArray(prefs.getString(KEY_PASSWORDS, null) ?: return emptyList())
        return buildList {
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                add(
                    PasswordEntry(
                        id = obj.getLong("id"),
                        origin = obj.getString("origin"),
                        username = obj.getString("username"),
                        password = obj.getString("password"),
                        createdAt = obj.getLong("createdAt")
                    )
                )
            }
        }
    }

    fun savePasswords(entries: List<PasswordEntry>) {
        val array = JSONArray()
        entries.forEach { entry ->
            array.put(
                JSONObject().apply {
                    put("id", entry.id)
                    put("origin", entry.origin)
                    put("username", entry.username)
                    put("password", entry.password)
                    put("createdAt", entry.createdAt)
                }
            )
        }
        prefs.edit().putString(KEY_PASSWORDS, array.toString()).apply()
    }

    fun loadPaymentCards(): List<PaymentCard> {
        val array = JSONArray(prefs.getString(KEY_CARDS, null) ?: return emptyList())
        return buildList {
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                add(
                    PaymentCard(
                        id = obj.getLong("id"),
                        nickname = obj.getString("nickname"),
                        cardholderName = obj.getString("cardholderName"),
                        cardNumber = obj.getString("cardNumber"),
                        expiryMonth = obj.getInt("expiryMonth"),
                        expiryYear = obj.getInt("expiryYear")
                    )
                )
            }
        }
    }

    fun savePaymentCards(cards: List<PaymentCard>) {
        val array = JSONArray()
        cards.forEach { card ->
            array.put(
                JSONObject().apply {
                    put("id", card.id)
                    put("nickname", card.nickname)
                    put("cardholderName", card.cardholderName)
                    put("cardNumber", card.cardNumber)
                    put("expiryMonth", card.expiryMonth)
                    put("expiryYear", card.expiryYear)
                }
            )
        }
        prefs.edit().putString(KEY_CARDS, array.toString()).apply()
    }

    fun loadAddresses(): List<ContactAddress> {
        val array = JSONArray(prefs.getString(KEY_ADDRESSES, null) ?: return emptyList())
        return buildList {
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                add(
                    ContactAddress(
                        id = obj.getLong("id"),
                        label = obj.getString("label"),
                        fullName = obj.getString("fullName"),
                        line1 = obj.getString("line1"),
                        line2 = obj.optString("line2", ""),
                        city = obj.getString("city"),
                        state = obj.optString("state", ""),
                        postalCode = obj.optString("postalCode", ""),
                        country = obj.getString("country"),
                        phone = obj.optString("phone", ""),
                        email = obj.optString("email", "")
                    )
                )
            }
        }
    }

    fun saveAddresses(addresses: List<ContactAddress>) {
        val array = JSONArray()
        addresses.forEach { address ->
            array.put(
                JSONObject().apply {
                    put("id", address.id)
                    put("label", address.label)
                    put("fullName", address.fullName)
                    put("line1", address.line1)
                    put("line2", address.line2)
                    put("city", address.city)
                    put("state", address.state)
                    put("postalCode", address.postalCode)
                    put("country", address.country)
                    put("phone", address.phone)
                    put("email", address.email)
                }
            )
        }
        prefs.edit().putString(KEY_ADDRESSES, array.toString()).apply()
    }

    fun loadIdentityDocuments(): List<IdentityDocument> {
        val array = JSONArray(prefs.getString(KEY_IDENTITY_DOCS, null) ?: return emptyList())
        return buildList {
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val type = runCatching { IdentityDocumentType.valueOf(obj.getString("type")) }
                    .getOrNull() ?: continue
                add(
                    IdentityDocument(
                        id = obj.getLong("id"),
                        type = type,
                        documentNumber = obj.getString("documentNumber"),
                        fullName = obj.getString("fullName"),
                        issuingCountry = obj.optString("issuingCountry", ""),
                        expiryDate = obj.optString("expiryDate", "")
                    )
                )
            }
        }
    }

    fun saveIdentityDocuments(documents: List<IdentityDocument>) {
        val array = JSONArray()
        documents.forEach { document ->
            array.put(
                JSONObject().apply {
                    put("id", document.id)
                    put("type", document.type.name)
                    put("documentNumber", document.documentNumber)
                    put("fullName", document.fullName)
                    put("issuingCountry", document.issuingCountry)
                    put("expiryDate", document.expiryDate)
                }
            )
        }
        prefs.edit().putString(KEY_IDENTITY_DOCS, array.toString()).apply()
    }

    companion object {
        private const val KEY_PASSWORDS = "passwords"
        private const val KEY_CARDS = "payment_cards"
        private const val KEY_ADDRESSES = "addresses"
        private const val KEY_IDENTITY_DOCS = "identity_documents"
    }
}
