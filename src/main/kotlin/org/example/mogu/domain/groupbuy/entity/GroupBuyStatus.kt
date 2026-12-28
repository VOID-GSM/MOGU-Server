package org.example.mogu.domain.groupbuy.entity

enum class GroupBuyStatus {
    RECRUITING, CLOSED, COMPLETED, CANCELED, PAYMENT_COMPLETED, ORDER_COMPLETED;

    fun canChangeTo(next: GroupBuyStatus): Boolean = when (this) {
        RECRUITING -> next == CLOSED || next == CANCELED
        CLOSED -> next == CANCELED || next == PAYMENT_COMPLETED
        PAYMENT_COMPLETED -> next == ORDER_COMPLETED || next == CANCELED
        ORDER_COMPLETED -> next == COMPLETED
        COMPLETED, CANCELED -> false
    }
}
