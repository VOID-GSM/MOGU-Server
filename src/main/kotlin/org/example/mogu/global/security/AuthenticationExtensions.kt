package org.example.mogu.global.security

import org.springframework.security.core.Authentication

fun Authentication.userId(): Long = name.toLong()