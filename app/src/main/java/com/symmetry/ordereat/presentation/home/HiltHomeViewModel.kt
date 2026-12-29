package com.symmetry.ordereat.presentation.home

import com.symmetry.ordereat.domain.repository.AppClock
import com.symmetry.ordereat.domain.repository.MenuRepository
import com.symmetry.ordereat.domain.repository.SessionRepository
import com.symmetry.ordereat.domain.repository.SettingsRepository
import com.symmetry.ordereat.domain.repository.SyncRepository
import com.symmetry.ordereat.domain.usecase.SyncMasterDataUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/** 只負責注入；邏輯在共用模組的 [HomeViewModel] */
@HiltViewModel
class HiltHomeViewModel @Inject constructor(
    syncMasterData: SyncMasterDataUseCase,
    sessionRepository: SessionRepository,
    menuRepository: MenuRepository,
    settingsRepository: SettingsRepository,
    syncRepository: SyncRepository,
    clock: AppClock,
) : HomeViewModel(syncMasterData, sessionRepository, menuRepository, settingsRepository, syncRepository, clock)
