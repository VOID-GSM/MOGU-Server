package org.example.mogu.domain.groupbuy.entity

enum class GroupBuyStatus {
    RECRUITING, CLOSED, COMPLETED, CANCELED;

    fun canChangeTo(next: GroupBuyStatus): Boolean = when (next) {
        CANCELED -> this == RECRUITING || this == CLOSED
        else -> next.ordinal == ordinal + 1
    }
}