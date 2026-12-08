package com.meowl.was2up.common.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.time.Clock

/** 현재 시각은 주입받은 [Clock]으로만 구한다. 테스트에서 시각을 고정할 수 있게 한다. */
@Module
@InstallIn(SingletonComponent::class)
object ClockModule {
    @Provides
    fun provideClock(): Clock = Clock.systemUTC()
}
