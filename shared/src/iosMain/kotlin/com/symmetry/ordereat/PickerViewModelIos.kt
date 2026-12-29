package com.symmetry.ordereat

import com.symmetry.ordereat.presentation.picker.PickerEffect
import com.symmetry.ordereat.presentation.picker.PickerState
import com.symmetry.ordereat.presentation.picker.PickerViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

// state、effect 定義在泛型的 MviViewModel，到 Swift 會遺失型別，這裡用明確型別再公開一次

val PickerViewModel.pickerState: StateFlow<PickerState> get() = state
val PickerViewModel.pickerEffect: Flow<PickerEffect> get() = effect
