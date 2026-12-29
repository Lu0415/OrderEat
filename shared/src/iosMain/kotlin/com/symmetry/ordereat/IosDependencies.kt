package com.symmetry.ordereat

import com.symmetry.ordereat.data.time.SystemClock
import com.symmetry.ordereat.domain.usecase.CreateSessionUseCase
import com.symmetry.ordereat.domain.usecase.PickRandomRestaurantUseCase
import com.symmetry.ordereat.presentation.picker.PickerViewModel
import com.symmetry.ordereat.trial.FakeMenuRepository
import com.symmetry.ordereat.trial.FakeSessionRepository
import com.symmetry.ordereat.trial.FakeSettingsRepository

/** iOS 端組裝相依物件的地方，作用等同 Android 的 Hilt module。階段 C 換成真的 repository */
object IosDependencies {
    private val clock = SystemClock()
    private val menuRepository = FakeMenuRepository()
    private val settingsRepository = FakeSettingsRepository()
    private val sessionRepository = FakeSessionRepository(clock)

    fun pickerViewModel(mealType: String): ViewModelHost<PickerViewModel> = ViewModelHost(
        PickerViewModel(
            mealType = mealType,
            pickRandomRestaurant = PickRandomRestaurantUseCase(),
            createSession = CreateSessionUseCase(sessionRepository, clock),
            settingsRepository = settingsRepository,
            clock = clock,
            menuRepository = menuRepository,
            sessionRepository = sessionRepository,
            canStartSession = false,
        ),
    )
}
