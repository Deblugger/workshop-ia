package com.workshop.demo.dto.auth

data class AuthResponse(
    val token: String,
    val username: String,
    val role: String
)
