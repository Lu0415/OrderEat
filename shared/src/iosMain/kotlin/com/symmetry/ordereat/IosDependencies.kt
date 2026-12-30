package com.symmetry.ordereat

import com.symmetry.ordereat.data.createDataLayer
import com.symmetry.ordereat.data.remote.ApiConfig
import com.symmetry.ordereat.data.time.SystemClock
import com.symmetry.ordereat.domain.usecase.CreateSessionUseCase
import com.symmetry.ordereat.domain.usecase.PickRandomRestaurantUseCase
import com.symmetry.ordereat.domain.usecase.SyncMasterDataUseCase
import com.symmetry.ordereat.presentation.home.HomeViewModel
import com.symmetry.ordereat.presentation.picker.PickerViewModel
import com.symmetry.ordereat.presentation.restaurants.RestaurantDetailViewModel
import com.symmetry.ordereat.presentation.restaurants.RestaurantsViewModel

/** iOS 端組裝相依物件的地方，作用等同 Android 的 Hilt module */
object IosDependencies {
    private val clock = SystemClock()
    private val data = createDataLayer(ApiConfig(BuildSecrets.SCRIPT_URL, BuildSecrets.API_TOKEN), clock)

    fun pickerViewModel(mealType: String): ViewModelHost<PickerViewModel> = ViewModelHost(
        PickerViewModel(
            mealType = mealType,
            pickRandomRestaurant = PickRandomRestaurantUseCase(),
            createSession = CreateSessionUseCase(data.sessions, clock),
            settingsRepository = data.settings,
            clock = clock,
            menuRepository = data.menu,
            sessionRepository = data.sessions,
            canStartSession = false,
        ),
    )

    fun homeViewModel(): ViewModelHost<HomeViewModel> = ViewModelHost(
        HomeViewModel(
            syncMasterData = SyncMasterDataUseCase(data.sync),
            sessionRepository = data.sessions,
            menuRepository = data.menu,
            settingsRepository = data.settings,
            syncRepository = data.sync,
            clock = clock,
        ),
    )

    fun restaurantsViewModel(): ViewModelHost<RestaurantsViewModel> = ViewModelHost(RestaurantsViewModel(data.menu))

    fun restaurantDetailViewModel(restaurantId: String): ViewModelHost<RestaurantDetailViewModel> =
        ViewModelHost(RestaurantDetailViewModel(restaurantId, data.menu))
}
