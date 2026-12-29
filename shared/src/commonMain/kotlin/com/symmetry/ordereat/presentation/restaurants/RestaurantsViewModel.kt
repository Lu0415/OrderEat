package com.symmetry.ordereat.presentation.restaurants

import androidx.lifecycle.viewModelScope
import com.symmetry.ordereat.domain.model.Restaurant
import com.symmetry.ordereat.domain.repository.MenuRepository
import com.symmetry.ordereat.presentation.mvi.MviViewModel
import kotlinx.coroutines.launch

data class RestaurantsState(
    val restaurants: List<Restaurant> = emptyList(),
)

/** 列表只讀，沒有 Intent／Effect */
sealed interface RestaurantsIntent

sealed interface RestaurantsEffect

/** open 是為了讓 Android 用 Hilt 子類別注入 */
open class RestaurantsViewModel(
    menuRepository: MenuRepository,
) : MviViewModel<RestaurantsState, RestaurantsIntent, RestaurantsEffect>(RestaurantsState()) {

    init {
        viewModelScope.launch {
            menuRepository.observeRestaurants().collect { setState { copy(restaurants = it) } }
        }
    }

    override fun handleIntent(intent: RestaurantsIntent) = Unit
}
