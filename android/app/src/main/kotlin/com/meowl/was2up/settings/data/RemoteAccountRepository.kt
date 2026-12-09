package com.meowl.was2up.settings.data

import com.meowl.was2up.auth.data.AuthService
import com.meowl.was2up.auth.domain.HomeAddress
import com.meowl.was2up.auth.domain.ProfileRepository
import com.meowl.was2up.settings.domain.AccountProfile
import com.meowl.was2up.settings.domain.AccountRepository
import com.meowl.was2up.user.data.UserRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject

/** [AccountRepository]를 사용자 API와 로그인 서비스([AuthService])로 구현한다. 실패는 AppError로 던진다. */
class RemoteAccountRepository @Inject constructor(
    private val users: UserRepository,
    private val profiles: ProfileRepository,
    private val auth: AuthService,
) : AccountRepository {

    override suspend fun getProfile(): AccountProfile {
        val me = users.me().getOrThrow()
        val address = me.homeAddress
        val lat = me.homeLat
        val lng = me.homeLng
        val home = if (address != null && lat != null && lng != null) HomeAddress(address, lat, lng) else null
        return AccountProfile(nickname = me.nickname, home = home)
    }

    override suspend fun updateProfile(nickname: String, home: HomeAddress) = profiles.updateProfile(nickname, home)

    override suspend fun logout() = auth.logout()

    override suspend fun withdraw() {
        auth.withdraw().getOrThrow()
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class SettingsDataModule {
    @Binds
    abstract fun bindAccountRepository(impl: RemoteAccountRepository): AccountRepository
}
