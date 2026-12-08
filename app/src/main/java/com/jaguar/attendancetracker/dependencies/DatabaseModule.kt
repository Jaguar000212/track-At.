package com.jaguar.attendancetracker.dependencies

import android.content.Context
import androidx.room.Room
import com.jaguar.attendancetracker.backend.AttendanceDatabase
import com.jaguar.attendancetracker.backend.migrations.Migration10TO11
import com.jaguar.attendancetracker.backend.migrations.Migration11TO12
import com.jaguar.attendancetracker.backend.migrations.Migration12TO13
import com.jaguar.attendancetracker.backend.migrations.Migration13TO14
import com.jaguar.attendancetracker.backend.migrations.Migration8TO9
import com.jaguar.attendancetracker.backend.migrations.Migration9TO10
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideDatabase(
        @ApplicationContext context: Context
    ): AttendanceDatabase = Room.databaseBuilder(
        context, AttendanceDatabase::class.java, "AttendanceDB"
    ).addMigrations(
        Migration8TO9, Migration9TO10, Migration10TO11, Migration11TO12, Migration12TO13, Migration13TO14
    ).build()
}
