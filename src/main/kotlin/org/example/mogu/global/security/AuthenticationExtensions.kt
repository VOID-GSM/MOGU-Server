package org.example.mogu.global.security

import org.example.mogu.global.exception.InvalidAuthenticationException
import org.springframework.security.core.Authentication

fun Authentication.userId(): Long = name.toLongOrNull() ?: throw InvalidAuthenticationException()
