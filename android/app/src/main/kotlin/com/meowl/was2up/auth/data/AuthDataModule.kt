package com.meowl.was2up.auth.data

import com.meowl.was2up.auth.domain.AuthRepository
import com.meowl.was2up.auth.domain.ProfileRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class AuthDataModule {
    // TODO(eunsong): FR-U-01 E3에서 카카오 SDK·서버 연결 구현으로 교체
    @Binds
    abstract fun bindAuthRepository(impl: FakeAuthRepository): AuthRepository

    // TODO(yeahsel): FR-U-02 E3 네트워크 계층 병합 후 실제 Repository로 교체
    @Binds
    abstract fun bindProfileRepository(impl: FakeProfileRepository): ProfileRepository
}
