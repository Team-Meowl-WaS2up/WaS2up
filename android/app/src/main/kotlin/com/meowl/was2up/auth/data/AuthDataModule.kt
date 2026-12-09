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
    @Binds
    abstract fun bindAuthRepository(impl: RemoteAuthRepository): AuthRepository

    @Binds
    abstract fun bindProfileRepository(impl: RemoteProfileRepository): ProfileRepository
}
