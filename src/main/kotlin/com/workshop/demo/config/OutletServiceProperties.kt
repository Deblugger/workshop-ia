package com.workshop.demo.config

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties(prefix = "app.outlet-service")
data class OutletServiceProperties(
    val url: String
)
