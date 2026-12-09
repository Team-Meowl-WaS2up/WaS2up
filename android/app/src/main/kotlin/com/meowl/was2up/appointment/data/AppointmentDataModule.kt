package com.meowl.was2up.appointment.data

import com.meowl.was2up.appointment.domain.AppointmentEditRepository
import com.meowl.was2up.appointment.domain.AppointmentRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AppointmentDataModule {
    @Binds
    @Singleton
    abstract fun bindAppointmentRepository(impl: RemoteAppointmentRepository): AppointmentRepository

    @Binds
    @Singleton
    abstract fun bindAppointmentEditRepository(impl: RemoteAppointmentRepository): AppointmentEditRepository
}
