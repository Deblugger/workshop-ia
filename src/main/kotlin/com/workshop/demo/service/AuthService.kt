package com.workshop.demo.service

import com.workshop.demo.dto.UserRequest
import com.workshop.demo.dto.auth.AuthRequest
import com.workshop.demo.dto.auth.AuthResponse
import com.workshop.demo.exception.NotFoundException
import com.workshop.demo.repository.UserRepository
import com.workshop.demo.security.JwtService
import org.springframework.security.authentication.AuthenticationManager
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.userdetails.UserDetailsService
import org.springframework.stereotype.Service

@Service
class AuthService(
    private val authenticationManager: AuthenticationManager,
    private val userDetailsService: UserDetailsService,
    private val jwtService: JwtService,
    private val userRepository: UserRepository,
    private val userService: UserService
) {
    fun login(request: AuthRequest): AuthResponse {
        authenticationManager.authenticate(
            UsernamePasswordAuthenticationToken(request.username, request.password)
        )
        val userDetails = userDetailsService.loadUserByUsername(request.username)
        val user = userRepository.findByUsername(request.username)
            .orElseThrow { NotFoundException("User not found") }
        return AuthResponse(
            token = jwtService.generateToken(userDetails),
            username = userDetails.username,
            role = user.role.name
        )
    }

    fun register(request: UserRequest): AuthResponse {
        val userResponse = userService.create(request)
        val userDetails = userDetailsService.loadUserByUsername(request.username)
        return AuthResponse(
            token = jwtService.generateToken(userDetails),
            username = userDetails.username,
            role = userResponse.role.name
        )
    }
}
