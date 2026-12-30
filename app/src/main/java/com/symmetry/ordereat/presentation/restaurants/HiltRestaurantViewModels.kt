package com.symmetry.ordereat.presentation.restaurants

import com.symmetry.ordereat.domain.repository.MenuRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

// 只負責注入；邏輯在共用模組

@HiltViewModel
class HiltRestaurantsViewModel @Inject constructor(
    menuRepository: MenuRepository,
) : RestaurantsViewModel(menuRepository)

@HiltViewModel(assistedFactory = HiltRestaurantDetailViewModel.Factory::class)
class HiltRestaurantDetailViewModel @AssistedInject constructor(
    @Assisted restaurantId: String,
    menuRepository: MenuRepository,
) : RestaurantDetailViewModel(restaurantId, menuRepository) {
    @AssistedFactory
    interface Factory {
        fun create(restaurantId: String): HiltRestaurantDetailViewModel
    }
}
