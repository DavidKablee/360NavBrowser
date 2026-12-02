package com.ceexplorer.browser.data

data class PasswordEntry(
    val id: Long,
    val origin: String,
    val username: String,
    val password: String,
    val createdAt: Long
)
