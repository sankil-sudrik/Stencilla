package com.stencilla.app.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** What everybody together used. The keys of [limits] and [DayUsageDto.used] are picture, scan, outfit, tip and sign_up. */
@Serializable
data class AdminUsageDto(
    val accounts: Int,
    @SerialName("plus_accounts") val plusAccounts: Int,
    val limits: Map<String, Int>,
    val days: List<DayUsageDto>, // today first
)

@Serializable
data class DayUsageDto(val day: String, val used: Map<String, Int>)

@Serializable
data class AdminUserDto(
    val id: Int,
    val email: String,
    val role: String = "user", // user, admin or stopped
    val plan: String,
    @SerialName("plus_until") val plusUntil: String? = null,
    val joined: String,
    val pictures: Int, // in the last 30 days
    val scans: Int,
)

@Serializable
data class GivePlusDto(val days: Int)

@Serializable
data class StopAccountDto(val stopped: Boolean)
