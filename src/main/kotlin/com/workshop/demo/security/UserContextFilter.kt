package com.workshop.demo.security

import com.workshop.demo.entity.AppUserEntity
import com.workshop.demo.repository.UserRepository
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.slf4j.MDC
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.stereotype.Component
import org.springframework.web.filter.OncePerRequestFilter

@Component
class UserContextFilter(
    private val userRepository: UserRepository
) : OncePerRequestFilter() {

    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain
    ) {
        try {
            val auth = SecurityContextHolder.getContext().authentication
            if (auth != null && auth.isAuthenticated && auth.name != "anonymousUser") {
                userRepository.findByUsername(auth.name).ifPresent { user ->
                    MDC.put("userId", user.userId.toString())
                    MDC.put("username", user.username)
                    MDC.put("userRole", user.role.name)
                    MDC.put("outletId", user.outlet?.outletId?.toString() ?: "none")
                    request.setAttribute(CURRENT_USER_ATTRIBUTE, user)
                }
            }
            filterChain.doFilter(request, response)
        } finally {
            MDC.remove("userId")
            MDC.remove("username")
            MDC.remove("userRole")
            MDC.remove("outletId")
        }
    }

    companion object {
        const val CURRENT_USER_ATTRIBUTE = "com.workshop.demo.currentUser"
    }
}
