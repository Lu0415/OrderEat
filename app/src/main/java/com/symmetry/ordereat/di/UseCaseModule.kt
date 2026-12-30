package com.symmetry.ordereat.di

import com.symmetry.ordereat.domain.repository.AppClock
import com.symmetry.ordereat.domain.repository.SessionRepository
import com.symmetry.ordereat.domain.repository.SyncRepository
import com.symmetry.ordereat.domain.usecase.BuildOrderSummaryUseCase
import com.symmetry.ordereat.domain.usecase.CreateSessionUseCase
import com.symmetry.ordereat.domain.usecase.FindMissingMembersUseCase
import com.symmetry.ordereat.domain.usecase.FormatOrderTextUseCase
import com.symmetry.ordereat.domain.usecase.PickRandomRestaurantUseCase
import com.symmetry.ordereat.domain.usecase.SaveManualLineUseCase
import com.symmetry.ordereat.domain.usecase.SaveMenuItemLineUseCase
import com.symmetry.ordereat.domain.usecase.SubmitSessionUseCase
import com.symmetry.ordereat.domain.usecase.SyncMasterDataUseCase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** UseCase 在共用模組，不能標 @Inject，改在這裡提供 */
@Module
@InstallIn(SingletonComponent::class)
object UseCaseModule {
    @Provides
    fun createSession(repository: SessionRepository, clock: AppClock) = CreateSessionUseCase(repository, clock)

    @Provides
    fun submitSession(repository: SessionRepository) = SubmitSessionUseCase(repository)

    @Provides
    fun syncMasterData(repository: SyncRepository) = SyncMasterDataUseCase(repository)

    @Provides
    fun saveMenuItemLine(repository: SessionRepository, clock: AppClock) = SaveMenuItemLineUseCase(repository, clock)

    @Provides
    fun saveManualLine(repository: SessionRepository, clock: AppClock) = SaveManualLineUseCase(repository, clock)

    @Provides
    fun pickRandomRestaurant() = PickRandomRestaurantUseCase()

    @Provides
    fun buildOrderSummary() = BuildOrderSummaryUseCase()

    @Provides
    fun findMissingMembers() = FindMissingMembersUseCase()

    @Provides
    fun formatOrderText() = FormatOrderTextUseCase()
}
