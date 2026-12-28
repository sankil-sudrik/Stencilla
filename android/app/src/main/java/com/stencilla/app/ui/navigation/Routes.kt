package com.stencilla.app.ui.navigation

object Routes {
    const val AUTH        = "auth"
    const val ONBOARDING  = "onboarding"
    const val TODAY       = "today"
    const val OUTFIT      = "today"      // alias - OutfitScreen maps to today tab
    const val CLOSET      = "closet"
    const val PLANNER     = "planner"
    const val PROFILE     = "profile"
    const val AVATAR      = "profile"    // alias - avatar is part of profile tab
    const val ADD_ITEM    = "add_item?for={itemId}"
    fun addItem(photoFor: String? = null) = "add_item" + (photoFor?.let { "?for=$it" } ?: "")
    const val ITEM        = "item/{itemId}"
    fun item(id: String) = "item/$id"
    const val VERIFIER    = "verifier"
    const val STYLE_NOTES = "style_notes"
    const val CREATE_OUTFIT = "create_outfit"
    const val HISTORY = "outfit_history"
    const val PROFILE_DETAIL = "profile_detail/{section}"
    fun profileDetail(section: String) = "profile_detail/$section"
}
