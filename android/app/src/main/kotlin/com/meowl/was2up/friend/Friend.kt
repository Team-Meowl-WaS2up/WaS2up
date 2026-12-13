package com.meowl.was2up.friend

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import com.meowl.was2up.R
import com.meowl.was2up.common.ui.theme.FriendCardBerry
import com.meowl.was2up.common.ui.theme.FriendCardPeach
import com.meowl.was2up.common.ui.theme.FriendCardSand
import com.meowl.was2up.common.ui.theme.FriendCardSky
import com.meowl.was2up.common.ui.theme.FriendCardSprout

/** 마을 친구 9명. 우리 팀이 직접 그린 캐릭터다(SRS 6.3). [key]는 기기에 저장하는 값이라 바꾸지 않는다. */
enum class Friend(
    val key: String,
    @param:StringRes val nameRes: Int,
    @param:DrawableRes val imageRes: Int,
    val cardColor: Color,
    /** 잡혔을 때 번갈아 보이는 바둥거리는 그림 두 장. */
    @param:DrawableRes val grabImageRes: Pair<Int, Int>,
) {
    CAT("cat", R.string.friend_cat, R.drawable.friend_cat, FriendCardPeach, R.drawable.friend_cat_grab1 to R.drawable.friend_cat_grab2),
    OWL("owl", R.string.friend_owl, R.drawable.friend_owl, FriendCardSky, R.drawable.friend_owl_grab1 to R.drawable.friend_owl_grab2),
    SQUIRREL("squirrel", R.string.friend_squirrel, R.drawable.friend_squirrel, FriendCardSprout, R.drawable.friend_squirrel_grab1 to R.drawable.friend_squirrel_grab2),
    DOG("dog", R.string.friend_dog, R.drawable.friend_dog, FriendCardBerry, R.drawable.friend_dog_grab1 to R.drawable.friend_dog_grab2),
    FROG("frog", R.string.friend_frog, R.drawable.friend_frog, FriendCardSky, R.drawable.friend_frog_grab1 to R.drawable.friend_frog_grab2),
    BEAR("bear", R.string.friend_bear, R.drawable.friend_bear, FriendCardSprout, R.drawable.friend_bear_grab1 to R.drawable.friend_bear_grab2),
    DUCK("duck", R.string.friend_duck, R.drawable.friend_duck, FriendCardPeach, R.drawable.friend_duck_grab1 to R.drawable.friend_duck_grab2),
    PIG("pig", R.string.friend_pig, R.drawable.friend_pig, FriendCardSand, R.drawable.friend_pig_grab1 to R.drawable.friend_pig_grab2),
    MUSHROOM("mushroom", R.string.friend_mushroom, R.drawable.friend_mushroom, FriendCardBerry, R.drawable.friend_mushroom_grab1 to R.drawable.friend_mushroom_grab2),
    ;

    fun next(): Friend = entries[(ordinal + 1) % entries.size]

    companion object {
        fun fromKey(key: String?): Friend = entries.firstOrNull { it.key == key } ?: CAT

        /**
         * 다른 참여자의 얼굴. 고른 친구는 기기에만 저장되고 서버는 모르므로, 사용자 ID로 정해 항상 같게 보이게 한다.
         */
        fun forUser(userId: Long): Friend = entries[Math.floorMod(userId, entries.size.toLong()).toInt()]
    }
}
