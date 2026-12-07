package com.meowl.was2up.appointment.data

import com.meowl.was2up.appointment.domain.AppointmentRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AppointmentDataModule {
    // TODO(yeahsel): FR-A-02 서버 약속 API(S4) 병합 후 실제 Repository로 교체
    @Binds
    @Singleton
    abstract fun bindAppointmentRepository(impl: FakeAppointmentRepository): AppointmentRepository
}
