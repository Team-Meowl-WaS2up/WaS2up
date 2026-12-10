package com.meowl.was2up.friend

import android.content.Context
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

private const val PREFS_NAME = "friend"
private const val KEY_SELECTED = "selected"

/** 고른 친구를 이 휴대폰에 저장한다. */
@Singleton
class FriendStore @Inject constructor(@ApplicationContext context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _selected = MutableStateFlow(Friend.fromKey(prefs.getString(KEY_SELECTED, null)))
    val selected: StateFlow<Friend> = _selected.asStateFlow()

    fun select(friend: Friend) {
        prefs.edit { putString(KEY_SELECTED, friend.key) }
        _selected.value = friend
    }
}
