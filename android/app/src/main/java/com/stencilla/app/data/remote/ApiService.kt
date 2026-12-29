package com.stencilla.app.data.remote

import com.stencilla.app.data.remote.dto.*
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.*

interface ApiService {

    // ─── Auth ────────────────────────────────────────────────────────────────
    @POST("auth/register")
    suspend fun register(@Body request: RegisterRequest): TokenResponse

    @POST("auth/login")
    suspend fun login(@Body request: LoginRequest): TokenResponse

    @POST("auth/change-password")
    suspend fun changePassword(@Body request: PasswordChangeRequest): TokenResponse

    @POST("auth/forgot-password")
    suspend fun sendResetCode(@Body request: EmailRequest): Response<Unit>

    @POST("auth/reset-password")
    suspend fun resetPassword(@Body request: PasswordResetRequest): TokenResponse

    @POST("auth/email/send-code")
    suspend fun sendEmailCode(): Response<Unit>

    @POST("auth/email/confirm")
    suspend fun confirmEmail(@Body request: CodeRequest): Response<Unit>

    @POST("auth/delete-account")
    suspend fun deleteAccount(@Body request: PasswordConfirmRequest): Response<Unit>

    // ─── Profile ─────────────────────────────────────────────────────────────
    @GET("users/me")
    suspend fun getProfile(): ProfileDto

    @GET("users/me/plan")
    suspend fun getPlan(): MyPlanDto

    @PUT("users/me")
    suspend fun updateProfile(@Body request: ProfileDto): ProfileDto

    // ─── Wardrobe ────────────────────────────────────────────────────────────
    @Multipart
    @POST("wardrobe/pieces")
    suspend fun findPieces(@Part image: MultipartBody.Part, @Part("correction") correction: RequestBody? = null): FoundPiecesResponse

    @POST("wardrobe/analytics")
    suspend fun getWardrobeAnalytics(@Body request: WardrobeAnalyticsRequestDto): WardrobeAnalyticsResponseDto

    // ─── Outfits ─────────────────────────────────────────────────────────────
    @POST("outfits/suggest")
    suspend fun suggestOutfit(@Body request: OutfitRequest): OutfitResponse

    // ─── Closet backup ───────────────────────────────────────────────────────
    /** The [limit] records behind [after] ("kind/id"), or the first ones. */
    @GET("closet")
    suspend fun listClosetRecords(@Query("limit") limit: Int, @Query("after") after: String?): List<ClosetRecordDto>

    @Multipart
    @PUT("closet/{kind}/{id}")
    suspend fun saveClosetRecord(
        @Path("kind") kind: String,
        @Path("id") id: String,
        @Part("data") data: RequestBody,
    ): Response<Unit>

    @DELETE("closet/{kind}/{id}")
    suspend fun deleteClosetRecord(@Path("kind") kind: String, @Path("id") id: String): Response<Unit>

    // ─── Verifier ────────────────────────────────────────────────────────────
    /** [slots] is a JSON list of [PictureSlotDto]; the photos show the first pieces in that list. */
    @Multipart
    @POST("outfits/image")
    suspend fun createOutfitPicture(@Part("slots") slots: RequestBody, @Part("figure") figure: RequestBody, @Part images: List<MultipartBody.Part>): ResponseBody

    @Multipart
    @POST("verifier/analyze")
    suspend fun analyzeOutfit(
        @Part image: MultipartBody.Part,
        @Part("consent") consent: RequestBody,
        @Part("retain_on_server") retainOnServer: RequestBody,
    ): OutfitVerificationResponse

    // ─── Style Notes ─────────────────────────────────────────────────────────
    @GET("stylenotes")
    suspend fun listStyleNotes(): List<StyleNoteDto>

    @POST("stylenotes")
    suspend fun createStyleNote(@Body request: StyleNoteCreateDto): StyleNoteDto

    @PUT("stylenotes/{id}")
    suspend fun updateStyleNote(@Path("id") id: Int, @Body request: StyleNoteUpdateDto): StyleNoteDto

    @DELETE("stylenotes/{id}")
    suspend fun deleteStyleNote(@Path("id") id: Int)

    // ─── Planner ─────────────────────────────────────────────────────────────
    @GET("planner/events")
    suspend fun listEvents(
        @Query("from_date") fromDate: String? = null,
        @Query("to_date") toDate: String? = null,
    ): List<PlannerEventDto>

    @POST("planner/events")
    suspend fun createEvent(@Body request: PlannerEventCreateDto): PlannerEventDto

    @PUT("planner/events/{id}")
    suspend fun updateEvent(@Path("id") id: Int, @Body request: PlannerEventUpdateDto): PlannerEventDto

    @DELETE("planner/events/{id}")
    suspend fun deleteEvent(@Path("id") id: Int)

    @POST("planner/events/{id}/outfit")
    suspend fun outfitForEvent(
        @Path("id") id: Int,
        @Body request: OutfitForEventRequestDto,
    ): OutfitForEventResponseDto
}
