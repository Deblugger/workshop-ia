package com.workshop.demo.security

import com.workshop.demo.entity.AppUserEntity
import com.workshop.demo.exception.NotFoundException
import org.springframework.stereotype.Component
import org.springframework.web.context.request.RequestContextHolder
import org.springframework.web.context.request.ServletRequestAttributes

@Component
class AuthenticatedUserProvider {

    fun currentUser(): AppUserEntity {
        val request = (RequestContextHolder.getRequestAttributes() as? ServletRequestAttributes)?.request
        return request?.getAttribute(UserContextFilter.CURRENT_USER_ATTRIBUTE) as? AppUserEntity
            ?: throw NotFoundException("Authenticated user not found in request context")
    }
}
