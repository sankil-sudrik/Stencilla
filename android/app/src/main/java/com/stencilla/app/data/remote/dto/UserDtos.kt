package com.stencilla.app.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ProfileDto(
    val email: String? = null, // read-only: the server ignores it on save
    @SerialName("email_verified") val emailVerified: Boolean? = null, // read-only too; null: cannot be confirmed
    @SerialName("full_name") val fullName: String? = null,
    val age: Int? = null,
    val gender: String? = null,
    val lifestyle: String? = null,
    @SerialName("height_cm") val heightCm: Int? = null,
    @SerialName("body_type") val bodyType: String? = null,
    @SerialName("skin_tone") val skinTone: String? = null,
    @SerialName("style_goal") val styleGoal: String? = null,
    @SerialName("preferred_colors") val preferredColors: String? = null,
    @SerialName("preferred_fits") val preferredFits: String? = null,
    @SerialName("preferred_silhouettes") val preferredSilhouettes: String? = null,
    @SerialName("comfort_priority") val comfortPriority: String? = null,
    @SerialName("formality_preference") val formalityPreference: String? = null,
    @SerialName("modesty_preference") val modestyPreference: String? = null,
    @SerialName("style_inspirations") val styleInspirations: String? = null,
    @SerialName("confidence_signals") val confidenceSignals: String? = null,
    // The server clears a field when it gets 0 or ""; nulls are left out of the request.
    @SerialName("weight_kg") val weightKg: Int? = null,
    @SerialName("chest_cm") val chestCm: Int? = null,
    @SerialName("waist_cm") val waistCm: Int? = null,
    @SerialName("hips_cm") val hipsCm: Int? = null,
    @SerialName("shoulder_cm") val shoulderCm: Int? = null,
    @SerialName("inseam_cm") val inseamCm: Int? = null,
    @SerialName("body_shape") val bodyShape: String? = null,
    @SerialName("top_size") val topSize: String? = null,
    @SerialName("bottom_size") val bottomSize: String? = null,
    @SerialName("preferred_bottom_fit") val preferredBottomFit: String? = null,
    @SerialName("work_dress_code") val workDressCode: String? = null,
    @SerialName("work_days") val workDays: String? = null, // "mon, tue, wed"
    @SerialName("shoe_size") val shoeSize: String? = null,
    val undertone: String? = null,
    @SerialName("hair_color") val hairColor: String? = null,
    @SerialName("hair_length") val hairLength: String? = null,
    @SerialName("metal_preference") val metalPreference: String? = null,
    @SerialName("accessory_preferences") val accessoryPreferences: String? = null,
    @SerialName("preferred_patterns") val preferredPatterns: String? = null,
    @SerialName("avoid_colors") val avoidColors: String? = null,
    @SerialName("avoid_materials") val avoidMaterials: String? = null,
    @SerialName("usual_occasions") val usualOccasions: String? = null,
    val climate: String? = null,
    @SerialName("budget_range") val budgetRange: String? = null,
    @SerialName("favorite_brands") val favoriteBrands: String? = null,
)
