package com.workshop.demo.dto

import jakarta.validation.constraints.NotBlank

data class BlockJobRequest(
    @field:NotBlank val reason: String
)
