package com.doorvaani.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.doorvaani.domain.model.RecentCall
import com.doorvaani.domain.model.RecentsFilter
import com.doorvaani.domain.model.UserPreferences
import com.doorvaani.domain.repository.FakePreferencesRepository
import com.doorvaani.domain.repository.FakeRecentsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Home dashboard + focus toggles. Recents stay live as calls complete.
 */
class SimpleHomeViewModel(
    private val prefsRepo: FakePreferencesRepository = FakePreferencesRepository
) : ViewModel() {

    private val _prefs = MutableStateFlow(prefsRepo.current())
    val prefs: StateFlow<UserPreferences> = _prefs.asStateFlow()

    private val _recentCalls = MutableStateFlow(FakeRecentsRepository.getRecentCalls(200))
    val recentCalls: StateFlow<List<RecentCall>> = _recentCalls.asStateFlow()

    private val _weeklyFlow = MutableStateFlow(FakeRecentsRepository.getWeeklyFlowCount())
    val weeklyFlow: StateFlow<Int> = _weeklyFlow.asStateFlow()

    init {
        viewModelScope.launch {
            prefsRepo.preferences.collect { _prefs.value = it }
        }
        viewModelScope.launch {
            FakeRecentsRepository.recents.collect {
                _recentCalls.value = FakeRecentsRepository.getRecentCalls(200)
                _weeklyFlow.value = FakeRecentsRepository.getWeeklyFlowCount()
            }
        }
    }

    fun toggleDharma() {
        prefsRepo.toggleDharmaMode()
    }

    fun toggleVastu() {
        prefsRepo.toggleVastuDialing()
    }

    fun setDharma(enabled: Boolean) {
        prefsRepo.setDharmaMode(enabled)
    }

    fun setVastu(enabled: Boolean) {
        prefsRepo.setVastuDialing(enabled)
    }

    fun setTheme(isSangam: Boolean) {
        prefsRepo.setThemeSangam(isSangam)
    }

    fun toggleCloudSync() {
        prefsRepo.toggleCloudSync()
    }

    fun toggleCommunityFederation() {
        prefsRepo.toggleCommunityFederation()
    }

    fun togglePremiumAi() {
        prefsRepo.togglePremiumAi()
    }

    fun toggleAutoRecordTrusted() {
        prefsRepo.toggleAutoRecordTrusted()
    }

    fun setEnhancedProtection(enabled: Boolean) {
        prefsRepo.setEnhancedProtection(enabled)
    }

    fun getRecentCalls(filter: RecentsFilter = RecentsFilter.ALL): List<RecentCall> =
        FakeRecentsRepository.getRecentCalls(50, filter)

    fun getWeeklyFlow(): Int = FakeRecentsRepository.getWeeklyFlowCount()
}
