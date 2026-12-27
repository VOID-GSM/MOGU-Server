package org.example.mogu.domain.user.dto.response

import org.example.mogu.domain.user.entity.User

data class UserResponse(
    val id: Long,
    val email: String,
    val name: String,
    val grade: Int?,
    val classNum: Int?,
    val number: Int?,
    val studentNumber: Int?,
    val termsAgreed: Boolean,
) {
    companion object {
        fun from(user: User) = UserResponse(
            user.id, user.email, user.name, user.grade, user.classNum, user.number, user.studentNumber, user.termsAgreed,
        )
    }
}
