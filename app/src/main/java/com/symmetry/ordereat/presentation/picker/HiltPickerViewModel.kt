package com.symmetry.ordereat.presentation.picker

import com.symmetry.ordereat.domain.repository.AppClock
import com.symmetry.ordereat.domain.repository.MenuRepository
import com.symmetry.ordereat.domain.repository.SessionRepository
import com.symmetry.ordereat.domain.repository.SettingsRepository
import com.symmetry.ordereat.domain.usecase.CreateSessionUseCase
import com.symmetry.ordereat.domain.usecase.PickRandomRestaurantUseCase
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel

/** 共用的 [PickerViewModel] 不能依賴 Hilt，由這層負責注入；邏輯都在共用模組 */
@HiltViewModel(assistedFactory = HiltPickerViewModel.Factory::class)
class HiltPickerViewModel @AssistedInject constructor(
    @Assisted mealType: String,
    pickRandomRestaurant: PickRandomRestaurantUseCase,
    createSession: CreateSessionUseCase,
    settingsRepository: SettingsRepository,
    clock: AppClock,
    menuRepository: MenuRepository,
    sessionRepository: SessionRepository,
) : PickerViewModel(
    mealType = mealType,
    pickRandomRestaurant = pickRandomRestaurant,
    createSession = createSession,
    settingsRepository = settingsRepository,
    clock = clock,
    menuRepository = menuRepository,
    sessionRepository = sessionRepository,
) {
    @AssistedFactory
    interface Factory {
        fun create(mealType: String): HiltPickerViewModel
    }
}
