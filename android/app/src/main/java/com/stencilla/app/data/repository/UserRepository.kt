package com.stencilla.app.data.repository

import com.stencilla.app.data.remote.ApiService
import com.stencilla.app.data.remote.dto.MyPlanDto
import com.stencilla.app.data.remote.dto.ProfileDto
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UserRepository @Inject constructor(private val api: ApiService) {

    suspend fun getProfile(): Result<ProfileDto> = runCatching { api.getProfile() }

    suspend fun getPlan(): Result<MyPlanDto> = runCatching { api.getPlan() }

    suspend fun updateProfile(request: ProfileDto): Result<ProfileDto> =
        runCatching { api.updateProfile(request) }
}
