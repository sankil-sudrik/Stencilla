package com.stencilla.app.ui.today

import androidx.compose.ui.graphics.Color
import com.stencilla.app.ui.designsystem.SColors

/**
 * Static design images used until the image engine is connected.
 * Slot numbers match the image slot map.
 */
object TodayPlaceholders {
    const val HERO_OUTFIT = "https://lh3.googleusercontent.com/aida-public/AB6AXuAl7rjg_sZjc2aBbFO565CsJPPCq9X566vrMjw7s2BeOy-5cGI3WySLPeU1p1yKr0PmTDUHnSp2OqynDaERouonGvopf7nwawadsMiJGb-46AsDVPo33Y2wrwYZduHpxsOl0_wgg-3882jIUqNccX5VBcpPtnBI56B8960sB4e4eEyUhqMWnTYoOEu0dlovGHOTi8_S16Ujg7nkmpTLXh5Nrdg51QGoKrFHSZDLeK2HN_XiWcdBM2us"            // slot 1
    const val ACCESSORY_BAG = "https://lh3.googleusercontent.com/aida-public/AB6AXuCFcbjFZ8JvFBvrnXfHX2qfCQA4sb2StS3m3pc7fMVlXh1sdoaTewZQpyrJ_2zIaR-lDO5_U1R1n1QwMsBAUeyVidjQDec0uX48kZr_rasQ4cscZY1ZJvs7MEAyKvGhLlHQOTTDBhCpdS0OXKwne9IvPPC8ol0sEa_HL-N9NzqQABc1D7-LK11LggrYq-DvXlw4DunDTVAOqgy8vDH4RlUW-N9cVODD-VcoMp39WXIynzAlN2pd7cZD"           // slot 2
    const val ACCESSORY_SHOES = "https://lh3.googleusercontent.com/aida-public/AB6AXuDWMqtLxJB3GsuKy07cL7xqC7AaWfV2EH3d4mTpf9Ck1bDr3MC6Xko-vO9qoYWGMS7yIG7RKaw_3XtKzjWPZuSjSmN9gHqSRtJQPtvUUeNPm0BZs-ADs0WQH-rxY_XxT4CIZWD-K2_O1bKRBQpgUOOuNzs_KEYOZJc30PCz7fK1eLIfU7okZb_eMRrJN7jT1mIW6uMdvRM_E_31FeRioOqpTtO0e0iPMcwgntUNPUECJu7c7rADSCpd"       // slot 3
    val ACCESSORIES = listOf(ACCESSORY_BAG, ACCESSORY_SHOES)

    val IDEAS: List<Pair<Color, String>> get() = listOf(                  // slots 4 to 6
        SColors.Placeholder1 to "https://lh3.googleusercontent.com/aida-public/AB6AXuAE9iOcRxW9dqeeF5XRwK3MbDgKZZ-0Lq2nFaODEKpk-ya1Fib_L6XubgwZn91q49iE1pej9TMd-tiPnKmeUUbuxYBluxxmKppX5Ehz0y1c3DmbRTrFons5DqVPbhWihIZZtBenEcYkNs6FVO52dmB3sFxvyC6MNZBvrRK0BYZjDyrsNx2xXnukTkGOpbyPcZtm9Zjlp_fWifOu-CIo6MtST7pcMTY7POKYN6bdjuLSWauqiHqmXJlR",
        SColors.Placeholder2 to "https://lh3.googleusercontent.com/aida-public/AB6AXuDCe22IG9fvE1_kr-46tr8HklWQxjzNwW_PdN9ibFgbK9FqosZ9U2A6F6UdY0RXUB3PkMyy221k_kHp0KOa1m8TDdslp1eXdVeQueTt1KAWC2Ft3Qweey8mLXujWBlEJOqTb7BOSSOSiRAsz0BgLg2d1Sf7QfD1pf9mRZPebC9oDxNxDuPncQwwvh4FLlrEeR9b2-ifFcZ2sMg6vjGojIeFbOnj3lDxtTkLTUl6kYWc4IvQMNY1OH6n",
        SColors.Placeholder3 to "https://lh3.googleusercontent.com/aida-public/AB6AXuCdT_kiZ2wXpnMtY13FCR0JL8jRT0VFeh--Ob_W5vusF-lQ0njWe1rwPdZ4RqrcSdlP_OnXR0nh_Jx0JqTvccUenjIx16u51IweUxmYh5MC_F0h0Tg9U89otxg4FqjWFYc53BPE9B3iMkakZy5v1BU5-W5YkVPyF7YHiQFDkz9Abs3i-9GCk4Yjuoe3wTEJOz90A-iLcgElLcbJ4MJFg8NW1cj06LOlldGeBrN7AXb7aGyj_8bjPKx-",
    )
}
