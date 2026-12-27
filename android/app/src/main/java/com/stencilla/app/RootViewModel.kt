package com.stencilla.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stencilla.app.data.repository.WardrobeRepository
import kotlinx.coroutines.launch
import com.stencilla.app.data.repository.AuthRepository
import com.stencilla.app.data.repository.ClosetBackup
import com.stencilla.app.data.repository.MannequinRepository
import com.stencilla.app.data.repository.PhotoFolder
import com.stencilla.app.data.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject

@HiltViewModel
class RootViewModel @Inject constructor(
    authRepository: AuthRepository,
    settingsRepository: SettingsRepository,
    wardrobeRepository: WardrobeRepository,
    closetBackup: ClosetBackup,
    photoFolder: PhotoFolder,
    mannequins: MannequinRepository,
) : ViewModel() {
    init {
        viewModelScope.launch { photoFolder.keepPhotos() }
        viewModelScope.launch { wardrobeRepository.cutOutPhotos() }
        viewModelScope.launch { mannequins.drawAll() }
        viewModelScope.launch { closetBackup.keepBackedUp(authRepository.accountFlow) }
    }

    val theme: Flow<String> = settingsRepository.themeFlow

    // true when a token is stored; emits once from DataStore (null-safe)
    val isLoggedIn: Flow<Boolean> = authRepository.tokenFlow
        .map { !it.isNullOrBlank() }
        .distinctUntilChanged()
}
