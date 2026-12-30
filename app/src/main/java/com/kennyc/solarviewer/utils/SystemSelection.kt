package com.kennyc.solarviewer.utils

import com.kennyc.solarviewer.data.LocalSettings
import com.kennyc.solarviewer.data.SolarRepository
import com.kennyc.solarviewer.data.model.SolarSystem
import kotlinx.coroutines.flow.first

private const val KEY_LAST_USED_SYSTEM = "KEY_LAST_USED_SYSTEM"

/** The last used system, falling back to the first one available. Null if there are no systems. */
suspend fun SolarRepository.findCurrentSystem(localSettings: LocalSettings): SolarSystem? {
    val lastUsed = localSettings.getStoredString(KEY_LAST_USED_SYSTEM, "")
    val systems = getSolarSystems().first()
    return systems.firstOrNull { it.id == lastUsed } ?: systems.firstOrNull()
}
