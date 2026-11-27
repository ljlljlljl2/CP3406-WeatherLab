package au.edu.jcu.assessment.weatherlab

import android.content.SharedPreferences
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.UUID

data class LabState(
    val metric: Metric = Metric.TEMPERATURE,
    val first: Reading = sampleReadings[0],
    val second: Reading = sampleReadings[1],
    val choice: Answer? = null,
    val round: String = UUID.randomUUID().toString(),
    val busy: Boolean = false,
    val live: Boolean = false,
    val hints: Boolean = true,
    val saveProgress: Boolean = false,
    val message: String? = null
) {
    val question get() = Question(metric, first, second)
}

class LabViewModel(
    private val repository: LabRepository,
    private val preferences: SharedPreferences
) : ViewModel() {
    private val mutableState = MutableStateFlow(LabState(
        hints = preferences.getBoolean("hints", true),
        saveProgress = preferences.getBoolean("saveProgress", false)
    ))
    val state = mutableState.asStateFlow()
    val stats = repository.stats.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun next(metric: Metric, rotate: Boolean = false) {
        val old = state.value
        if (old.busy) return
        val index = if (rotate) (old.first.city.ordinal + 1) % City.entries.size else 0
        mutableState.value = LabState(
            metric = metric,
            first = sampleReadings[index],
            second = sampleReadings[(index + 1) % sampleReadings.size],
            hints = old.hints,
            saveProgress = old.saveProgress
        )
    }

    fun loadLive() {
        val old = state.value
        if (old.busy) return
        mutableState.update { it.copy(busy = true, message = null) }
        viewModelScope.launch {
            try {
                val (first, second) = repository.fetch(old.first.city, old.second.city)
                mutableState.update {
                    it.copy(first = first, second = second, live = true, choice = null,
                        round = UUID.randomUUID().toString(), busy = false)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                mutableState.update { it.copy(busy = false, message = "Live weather unavailable. You can still use the displayed readings.") }
            }
        }
    }

    fun answer(answer: Answer) {
        val old = state.value
        if (old.busy || old.choice != null) return
        mutableState.update { it.copy(busy = true, message = null) }
        viewModelScope.launch {
            try {
                if (old.saveProgress) {
                    repository.record(Attempt(old.round, old.metric.name, answer == old.question.correct))
                }
                mutableState.update { it.copy(choice = answer, busy = false) }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                mutableState.update { it.copy(busy = false, message = "Could not save the answer. Try again.") }
            }
        }
    }

    fun showHints(enabled: Boolean) {
        preferences.edit().putBoolean("hints", enabled).apply()
        mutableState.update { it.copy(hints = enabled) }
    }

    fun saveProgress(enabled: Boolean) {
        preferences.edit().putBoolean("saveProgress", enabled).apply()
        mutableState.update { it.copy(saveProgress = enabled) }
    }

    fun clearProgress() {
        if (state.value.busy) return
        mutableState.update { it.copy(busy = true, message = null) }
        viewModelScope.launch {
            try {
                repository.clear()
                mutableState.update { LabState(hints = it.hints, saveProgress = it.saveProgress, message = "Learning history cleared.") }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                mutableState.update { it.copy(busy = false, message = "Could not clear history. Try again.") }
            }
        }
    }
}
