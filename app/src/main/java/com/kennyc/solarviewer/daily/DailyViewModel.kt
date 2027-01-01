package com.kennyc.solarviewer.daily

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kennyc.solarviewer.data.Clock
import com.kennyc.solarviewer.data.SolarRepository
import com.kennyc.solarviewer.data.model.ConsumptionStats
import com.kennyc.solarviewer.data.model.EMPTY_SYSTEM
import com.kennyc.solarviewer.data.model.ProductionStats
import com.kennyc.solarviewer.data.model.SolarGraphData
import com.kennyc.solarviewer.utils.ContentState
import com.kennyc.solarviewer.utils.ErrorState
import com.kennyc.solarviewer.utils.LoadingState
import com.kennyc.solarviewer.utils.UiState
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class DailyViewModel @Inject constructor(
    private val repo: SolarRepository,
    private val clock: Clock
) : ViewModel() {

    private val _selectedHour = MutableStateFlow<SolarGraphData?>(null)
    val selectedHour: StateFlow<SolarGraphData?> = _selectedHour.asStateFlow()

    private val _state = MutableStateFlow<UiState>(LoadingState)
    val state: StateFlow<UiState> = _state.asStateFlow()

    private var job: Job? = null

    fun setSelectedHour(hour: SolarGraphData?) {
        _selectedHour.value = hour
    }

    fun refresh() {
        job?.cancel()
        job = viewModelScope.launch {
            combine(
                repo.selectedDate(),
                repo.selectedSystem().filter { it != EMPTY_SYSTEM }
            ) { date, system -> date to system }
                .collectLatest { (date, system) ->
                    _state.value = LoadingState
                    _selectedHour.value = null
                    val start = clock.midnight(date)
                    val end = (start + TimeUnit.HOURS.toMillis(24))
                        .takeIf { !clock.isInFuture(it) }
                    _state.value = try {
                        coroutineScope {
                            val results = listOf(
                                async { repo.getProductionStats(system, start, end) },
                                async { repo.getConsumptionStats(system, start, end) }
                            ).awaitAll()
                            @Suppress("UNCHECKED_CAST")
                            val production = results[0] as List<ProductionStats>
                            @Suppress("UNCHECKED_CAST")
                            val consumption = results[1] as List<ConsumptionStats>
                            ContentState(groupByHour(consumption, production))
                        }
                    } catch (t: Throwable) {
                        ErrorState(t)
                    }
                }
        }
    }

    override fun onCleared() {
        super.onCleared()
        job?.cancel()
    }
}
