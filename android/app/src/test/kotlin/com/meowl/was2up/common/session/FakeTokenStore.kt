package com.meowl.was2up.common.session

import com.meowl.was2up.auth.data.TokenStore

class FakeTokenStore(
    override var accessToken: String? = null,
    override var profileComplete: Boolean = false,
) : TokenStore {
    override fun save(accessToken: String, profileComplete: Boolean) {
        this.accessToken = accessToken
        this.profileComplete = profileComplete
    }

    override fun markProfileComplete() {
        profileComplete = true
    }

    override fun clear() {
        accessToken = null
        profileComplete = false
    }
}
