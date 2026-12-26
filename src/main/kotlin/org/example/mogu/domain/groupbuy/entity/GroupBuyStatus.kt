package org.example.mogu.domain.groupbuy.entity

enum class GroupBuyStatus {
    RECRUITING, CLOSED, COMPLETED, CANCELED;

    fun canChangeTo(next: GroupBuyStatus): Boolean = when (this) {
        RECRUITING -> next == CLOSED || next == CANCELED
        CLOSED -> next == COMPLETED || next == CANCELED
        COMPLETED, CANCELED -> false
    }
}
