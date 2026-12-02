package com.ceexplorer.browser.data

data class ContactAddress(
    val id: Long,
    val label: String,
    val fullName: String,
    val line1: String,
    val line2: String,
    val city: String,
    val state: String,
    val postalCode: String,
    val country: String,
    val phone: String,
    val email: String
)
