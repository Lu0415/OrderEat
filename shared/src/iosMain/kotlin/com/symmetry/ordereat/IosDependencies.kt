package com.symmetry.ordereat

import com.symmetry.ordereat.data.createDataLayer
import com.symmetry.ordereat.data.remote.ApiConfig
import com.symmetry.ordereat.data.time.SystemClock
import com.symmetry.ordereat.domain.usecase.CreateSessionUseCase
import com.symmetry.ordereat.domain.usecase.PickRandomRestaurantUseCase
import com.symmetry.ordereat.presentation.picker.PickerViewModel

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

    /** 下載菜單；成功回傳 null，失敗回傳錯誤訊息。階段 D 改用共用的 ViewModel */
    suspend fun sync(): String? = data.sync.syncMasterData().exceptionOrNull()?.let { it.message ?: "同步失敗" }
}
