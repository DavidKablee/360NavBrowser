package com.ceexplorer.browser.data

enum class IdentityDocumentType(val label: String) {
    DRIVERS_LICENSE("Driver's license"),
    IDENTITY_CARD("Identity card"),
    PASSPORT("Passport")
}

data class IdentityDocument(
    val id: Long,
    val type: IdentityDocumentType,
    val documentNumber: String,
    val fullName: String,
    val issuingCountry: String,
    val expiryDate: String
)
