package org.example.mogu.domain.user.dto.response

import org.example.mogu.domain.user.entity.User

data class UserResponse(
    val id: Long,
    val email: String,
    val name: String,
) {
    companion object {
        fun from(user: User) = UserResponse(user.id, user.email, user.name)
    }
}