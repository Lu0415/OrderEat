package com.symmetry.ordereat.presentation.restaurants

import androidx.lifecycle.viewModelScope
import com.symmetry.ordereat.domain.model.Restaurant
import com.symmetry.ordereat.domain.model.RestaurantMenu
import com.symmetry.ordereat.domain.repository.MenuRepository
import com.symmetry.ordereat.presentation.mvi.MviViewModel
import com.symmetry.ordereat.presentation.photo.photoMessage
import kotlinx.coroutines.launch

data class RestaurantDetailState(
    val restaurant: Restaurant? = null,
    val menu: RestaurantMenu = RestaurantMenu.Empty,
    val uploading: Boolean = false,
)

sealed interface RestaurantDetailIntent {
    /** 拍照或相簿挑選後的 uri */
    data class PhotoSelected(val uri: String) : RestaurantDetailIntent
}

sealed interface RestaurantDetailEffect {
    data class ShowMessage(val message: String) : RestaurantDetailEffect
}

/** 餐廳資料只讀（以 Sheet 為準），只能換菜單照片。open 是為了讓 Android 用 Hilt 子類別注入 */
open class RestaurantDetailViewModel(
    private val restaurantId: String,
    private val menuRepository: MenuRepository,
) : MviViewModel<RestaurantDetailState, RestaurantDetailIntent, RestaurantDetailEffect>(RestaurantDetailState()) {

    init {
        viewModelScope.launch {
            menuRepository.observeRestaurant(restaurantId).collect { setState { copy(restaurant = it) } }
        }
        viewModelScope.launch {
            menuRepository.observeMenu(restaurantId).collect { setState { copy(menu = it) } }
        }
    }

    override fun handleIntent(intent: RestaurantDetailIntent) {
        when (intent) {
            is RestaurantDetailIntent.PhotoSelected -> upload(intent.uri)
        }
    }

    private fun upload(uri: String) {
        if (currentState.uploading) return
        setState { copy(uploading = true) }
        viewModelScope.launch {
            val message = menuRepository.uploadMenuPhoto(restaurantId, uri).photoMessage()
            setState { copy(uploading = false) }
            sendEffect(RestaurantDetailEffect.ShowMessage(message))
        }
    }
}
