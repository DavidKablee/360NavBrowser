package com.ceexplorer.browser.data

/**
 * CVV is intentionally never stored — matches how Chrome/most password
 * managers handle saved cards; it's re-entered at checkout each time.
 */
data class PaymentCard(
    val id: Long,
    val nickname: String,
    val cardholderName: String,
    val cardNumber: String,
    val expiryMonth: Int,
    val expiryYear: Int
) {
    val lastFour: String get() = cardNumber.takeLast(4)
}
