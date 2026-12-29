package com.symmetry.ordereat

import com.symmetry.ordereat.presentation.home.HomeEffect
import com.symmetry.ordereat.presentation.home.HomeState
import com.symmetry.ordereat.presentation.home.HomeViewModel
import com.symmetry.ordereat.presentation.picker.PickerEffect
import com.symmetry.ordereat.presentation.picker.PickerState
import com.symmetry.ordereat.presentation.picker.PickerViewModel
import com.symmetry.ordereat.presentation.restaurants.RestaurantDetailState
import com.symmetry.ordereat.presentation.restaurants.RestaurantDetailViewModel
import com.symmetry.ordereat.presentation.restaurants.RestaurantsState
import com.symmetry.ordereat.presentation.restaurants.RestaurantsViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

// state、effect 定義在泛型的 MviViewModel，到 Swift 會遺失型別，這裡用明確型別再公開一次

val PickerViewModel.pickerState: StateFlow<PickerState> get() = state
val PickerViewModel.pickerEffect: Flow<PickerEffect> get() = effect

val HomeViewModel.homeState: StateFlow<HomeState> get() = state
val HomeViewModel.homeEffect: Flow<HomeEffect> get() = effect

val RestaurantsViewModel.restaurantsState: StateFlow<RestaurantsState> get() = state

val RestaurantDetailViewModel.detailState: StateFlow<RestaurantDetailState> get() = state
