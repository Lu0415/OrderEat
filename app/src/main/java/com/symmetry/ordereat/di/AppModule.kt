package com.symmetry.ordereat.di

import android.content.Context
import com.symmetry.ordereat.BuildConfig
import com.symmetry.ordereat.data.DataLayer
import com.symmetry.ordereat.data.createDataLayer
import com.symmetry.ordereat.data.photo.AndroidMenuPhotoStore
import com.symmetry.ordereat.data.remote.ApiConfig
import com.symmetry.ordereat.data.sync.UploadScheduler
import com.symmetry.ordereat.data.sync.WorkManagerUploadScheduler
import com.symmetry.ordereat.data.time.SystemClock
import com.symmetry.ordereat.domain.repository.AppClock
import com.symmetry.ordereat.domain.repository.MemberRepository
import com.symmetry.ordereat.domain.repository.MenuRepository
import com.symmetry.ordereat.domain.repository.SessionRepository
import com.symmetry.ordereat.domain.repository.SettingsRepository
import com.symmetry.ordereat.domain.repository.SyncRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideClock(): AppClock = SystemClock()

    @Provides
    fun provideUploadScheduler(impl: WorkManagerUploadScheduler): UploadScheduler = impl

    /** 資料層在共用模組，這裡只提供 Android 專屬的部分 */
    @Provides
    @Singleton
    fun provideDataLayer(
        @ApplicationContext context: Context,
        clock: AppClock,
        scheduler: UploadScheduler,
        photoStore: AndroidMenuPhotoStore,
    ): DataLayer = createDataLayer(
        context = context,
        apiConfig = ApiConfig(BuildConfig.SCRIPT_URL, BuildConfig.API_TOKEN),
        clock = clock,
        scheduler = scheduler,
        photoStore = photoStore,
        logRequests = BuildConfig.DEBUG,
    )

    @Provides
    fun provideMenuRepository(data: DataLayer): MenuRepository = data.menu

    @Provides
    fun provideMemberRepository(data: DataLayer): MemberRepository = data.members

    @Provides
    fun provideSessionRepository(data: DataLayer): SessionRepository = data.sessions

    @Provides
    fun provideSettingsRepository(data: DataLayer): SettingsRepository = data.settings

    @Provides
    fun provideSyncRepository(data: DataLayer): SyncRepository = data.sync
}
