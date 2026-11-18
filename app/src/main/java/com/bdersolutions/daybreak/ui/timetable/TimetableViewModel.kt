package com.bdersolutions.daybreak.ui.timetable

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.bdersolutions.daybreak.AppContainer
import com.bdersolutions.daybreak.data.cache.CachedWeek
import com.bdersolutions.daybreak.data.cache.TimetableCache
import com.bdersolutions.daybreak.data.repository.RefreshResult
import com.bdersolutions.daybreak.data.repository.SchoolDataRepository
import com.bdersolutions.daybreak.data.repository.TimetableRepository
import com.bdersolutions.daybreak.data.repository.TimetableSyncStatus
import com.bdersolutions.daybreak.data.repository.TimetableTarget
import com.bdersolutions.daybreak.data.session.DaybreakSession
import com.bdersolutions.daybreak.data.session.SessionStore
import com.bdersolutions.daybreak.data.settings.AppSettings
import com.bdersolutions.daybreak.data.settings.FavoriteTarget
import com.bdersolutions.daybreak.data.settings.SettingsRepository
import com.bdersolutions.daybreak.data.settings.reorderedByKeys
import com.bdersolutions.daybreak.data.settings.withToggled
import com.bdersolutions.daybreak.data.sync.SyncScheduler
import com.bdersolutions.daybreak.untis.UntisDirectory
import com.bdersolutions.daybreak.untis.UntisElement
import com.bdersolutions.daybreak.widget.WidgetUpdater
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

class TimetableViewModel(
    private val repository: TimetableRepository,
    sessionStore: SessionStore,
    private val settingsRepository: SettingsRepository,
    private val syncScheduler: SyncScheduler,
    private val widgetUpdater: WidgetUpdater,
    private val schoolData: SchoolDataRepository,
) : ViewModel() {
    private val _target = MutableStateFlow<TimetableTarget>(TimetableTarget.Own)
    val target: StateFlow<TimetableTarget> = _target.asStateFlow()

    /** Cache keys of class, teacher and room weeks being loaded right now. */
    private val elementLoading = MutableStateFlow<Set<String>>(emptySet())

    /** The last failed load of a class, teacher or room week, cleared when one succeeds. */
    private val elementError = MutableStateFlow<Throwable?>(null)

    /**
     * Loading and error state of the timetable on screen. The student's own timetable has the
     * repository's sync status; a class, teacher or room has its own, so a week that is still
     * loading shows the spinner instead of "free today".
     */
    val status: StateFlow<TimetableSyncStatus> = combine(
        repository.status,
        _target,
        elementLoading,
        elementError,
    ) { own, target, loading, error ->
        when (target) {
            TimetableTarget.Own -> own
            is TimetableTarget.Element -> TimetableSyncStatus(
                isLoading = loading.any { it.startsWith(target.cachePrefix) },
                lastSyncAt = own.lastSyncAt,
                lastError = error,
            )
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, repository.status.value)
    val settings: StateFlow<AppSettings> = settingsRepository.settings
    val session: StateFlow<DaybreakSession?> = sessionStore.session

    val directory: StateFlow<UntisDirectory?> = schoolData.directory

    /** Weeks of the selected class, teacher or room, keyed by [TimetableTarget.Element.cacheKey]. */
    private val elementWeeks = MutableStateFlow<Map<String, CachedWeek>>(emptyMap())
    private val elementRequests = mutableSetOf<String>()

    /** What the timetable shows: the student's cache, or the loaded weeks of the selected element. */
    val displayCache: StateFlow<TimetableCache> = combine(
        repository.cache,
        _target,
        elementWeeks,
    ) { own, target, weeks ->
        when (target) {
            TimetableTarget.Own -> own
            is TimetableTarget.Element -> TimetableCache(
                studentId = own.studentId,
                weeks = weeks
                    .filterKeys { it.startsWith(target.cachePrefix) }
                    .values
                    .associateBy { it.weekStart },
                lastSyncAt = own.lastSyncAt,
                // Holidays are the same for the whole school, so every view shows them.
                holidays = own.holidays,
            )
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, repository.cache.value)

    private val _events = MutableSharedFlow<Throwable>(extraBufferCapacity = 4)
    val events: SharedFlow<Throwable> = _events

    /** Emits once a manual refresh has loaded every week it asked for. */
    private val _refreshSucceeded = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val refreshSucceeded: SharedFlow<Unit> = _refreshSucceeded

    private val requestsInFlight = mutableSetOf<LocalDate>()

    private val _directoryFailed = MutableStateFlow(false)

    /** The list of classes, teachers and rooms could not be loaded; the picker then shows a retry. */
    val directoryFailed: StateFlow<Boolean> = _directoryFailed.asStateFlow()

    private var directoryJob: kotlinx.coroutines.Job? = null

    init {
        viewModelScope.launch {
            syncScheduler.schedule(settingsRepository.current())
        }
        ensureWeek(LocalDate.now(), force = false)
        loadDirectory()
    }

    /** Loads the classes, teachers and rooms (again). Does nothing while a load is running or once the list is there. */
    fun loadDirectory() {
        if (directoryJob?.isActive == true || schoolData.directory.value != null) return
        _directoryFailed.value = false
        directoryJob = viewModelScope.launch {
            try {
                schoolData.loadDirectory()
            } catch (error: kotlinx.coroutines.CancellationException) {
                throw error
            } catch (error: Exception) {
                _directoryFailed.value = true
            }
        }
    }

    /** Saves a change of the timetable layout, e.g. the zoom after a pinch. */
    fun updateDisplay(transform: (com.bdersolutions.daybreak.data.settings.TimetableDisplay) -> com.bdersolutions.daybreak.data.settings.TimetableDisplay) {
        settingsRepository.updateDisplay(transform)
    }

    fun setTarget(target: TimetableTarget) {
        if (target != _target.value) elementError.value = null
        _target.value = target
    }

    /** The classes, teachers and rooms the user pinned, in their own order. */
    val favorites: StateFlow<List<FavoriteTarget>> = settingsRepository.settings
        .map { it.favoriteTargets }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, settingsRepository.current().favoriteTargets)

    fun toggleFavorite(element: UntisElement) {
        settingsRepository.updateFavoriteTargets { it.withToggled(element) }
    }

    fun removeFavorite(key: String) {
        settingsRepository.updateFavoriteTargets { list -> list.filterNot { it.key == key } }
    }

    fun reorderFavorites(keys: List<String>) {
        settingsRepository.updateFavoriteTargets { it.reorderedByKeys(keys) }
    }

    fun ensureWeek(date: LocalDate, force: Boolean = false) {
        when (val current = _target.value) {
            TimetableTarget.Own -> ensureOwnWeek(date, force)
            is TimetableTarget.Element -> ensureElementWeek(current, date, force)
        }
    }

    fun refresh(date: LocalDate) {
        when (val current = _target.value) {
            TimetableTarget.Own -> refreshOwn(date)
            is TimetableTarget.Element -> refreshElement(current, date)
        }
    }

    private fun ensureOwnWeek(date: LocalDate, force: Boolean) {
        val week = repository.weekStartFor(date)
        if (!force && week in requestsInFlight) return
        if (force) requestsInFlight += week
        viewModelScope.launch {
            if (!force) requestsInFlight += week
            try {
                val result = repository.ensureWeek(date, force = force)
                if (result.successCount > 0) {
                    widgetUpdater.update()
                }
                val failure = result.error
                if (force && failure != null) {
                    _events.tryEmit(failure)
                }
            } catch (error: kotlinx.coroutines.CancellationException) {
                throw error
            } catch (error: Throwable) {
                if (force) _events.tryEmit(error)
            } finally {
                requestsInFlight -= week
            }
        }
    }

    private fun ensureElementWeek(target: TimetableTarget.Element, date: LocalDate, force: Boolean) {
        val week = repository.weekStartFor(date)
        val key = target.cacheKey(week)
        if (!force && (key in elementWeeks.value || key in elementRequests)) return
        elementRequests += key
        viewModelScope.launch {
            loadElementWeek(target, date)
        }
    }

    private fun refreshElement(target: TimetableTarget.Element, date: LocalDate) {
        viewModelScope.launch {
            val loaded = listOf(date, date.plusWeeks(1)).map { loadElementWeek(target, it) }
            if (loaded.all { it }) _refreshSucceeded.tryEmit(Unit)
        }
    }

    /** Loads one week of an element timetable. Returns false when it failed. */
    private suspend fun loadElementWeek(target: TimetableTarget.Element, date: LocalDate): Boolean {
        val week = repository.weekStartFor(date)
        val key = target.cacheKey(week)
        elementRequests += key
        elementLoading.update { it + key }
        return try {
            val lessons = schoolData.elementWeek(target.element, week)
            elementWeeks.update { it + (key to CachedWeek(week, lessons, System.currentTimeMillis())) }
            if (_target.value == target) elementError.value = null
            true
        } catch (error: kotlinx.coroutines.CancellationException) {
            throw error
        } catch (error: Throwable) {
            // A slow answer for the class or teacher the student already left must not show an error on the new one.
            if (_target.value == target) {
                elementError.value = error
                _events.tryEmit(error)
            }
            false
        } finally {
            elementRequests -= key
            elementLoading.update { it - key }
        }
    }

    private fun refreshOwn(date: LocalDate) {
        viewModelScope.launch {
            val result: RefreshResult? = try {
                repository.refreshWeeks(
                    listOf(
                        repository.weekStartFor(date),
                        repository.weekStartFor(date).plusWeeks(1),
                    ),
                )
            } catch (error: kotlinx.coroutines.CancellationException) {
                throw error
            } catch (error: Exception) {
                _events.tryEmit(error)
                null
            }
            if (result?.successCount ?: 0 > 0) {
                widgetUpdater.update()
            }
            result?.error?.let { _events.tryEmit(it) }
            if (result != null && result.error == null) {
                _refreshSucceeded.tryEmit(Unit)
            }
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(TimetableViewModel::class.java))
            return TimetableViewModel(
                repository = container.timetableRepository,
                sessionStore = container.sessionStore,
                settingsRepository = container.settingsRepository,
                syncScheduler = container.syncScheduler,
                widgetUpdater = container.widgetUpdater,
                schoolData = container.schoolData,
            ) as T
        }
    }
}
