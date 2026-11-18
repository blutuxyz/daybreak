package com.bdersolutions.daybreak.ui.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.bdersolutions.daybreak.AppContainer
import com.bdersolutions.daybreak.data.repository.SchoolDataRepository
import com.bdersolutions.daybreak.untis.UntisMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

/** The school's notices of today. */
/** Notices read longer ago than this are read again when their page opens. */
private const val STALE_MS = 60_000L

data class AccountUiState(
    val loading: Boolean = true,
    val messages: List<UntisMessage> = emptyList(),
    val error: Throwable? = null,
)

class AccountViewModel(
    private val schoolData: SchoolDataRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(AccountUiState())
    val state: StateFlow<AccountUiState> = _state.asStateFlow()

    private var loadedAt = 0L

    init {
        load()
    }

    /** Reads the notices again when the page is opened after a while: this view model outlives the page. */
    fun refreshIfStale(now: Long = System.currentTimeMillis()) {
        if (now - loadedAt >= STALE_MS) load()
    }

    fun load() {
        loadedAt = System.currentTimeMillis()
        val shown = _state.value.messages
        // Notices already on screen stay while they are read again, and survive a failed refresh.
        _state.value = _state.value.copy(loading = shown.isEmpty(), error = null)
        viewModelScope.launch {
            _state.value = try {
                AccountUiState(loading = false, messages = schoolData.messages(LocalDate.now()))
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (shown.isNotEmpty()) AccountUiState(loading = false, messages = shown) else AccountUiState(loading = false, error = error)
            }
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(AccountViewModel::class.java))
            return AccountViewModel(container.schoolData) as T
        }
    }
}
