package com.kennyc.solarviewer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kennyc.solarviewer.data.Clock
import com.kennyc.solarviewer.data.LocalSettings
import com.kennyc.solarviewer.data.SolarRepository
import com.kennyc.solarviewer.data.model.EMPTY_SYSTEM
import com.kennyc.solarviewer.data.model.SolarSystem
import com.kennyc.solarviewer.utils.findCurrentSystem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.Date
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class SystemsViewModel @Inject constructor(
    localSettings: LocalSettings,
    private val repo: SolarRepository,
    private val clock: Clock
) : ViewModel() {

    val currentTime: Date get() = clock.currentDate()

    val systems: Flow<List<SolarSystem>> = repo.getSolarSystems()

    val selectedSystem: StateFlow<SolarSystem> = repo.selectedSystem()

    val selectedDate: StateFlow<Date> = repo.selectedDate()

    init {
        viewModelScope.launch {
            repo.currentSystem = repo.findCurrentSystem(localSettings) ?: EMPTY_SYSTEM
        }
        setNewDate(currentTime)
    }

    fun setNewDate(newDate: Date) {
        repo.currentDate = newDate
    }
}
