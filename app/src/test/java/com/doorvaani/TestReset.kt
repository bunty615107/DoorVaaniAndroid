package com.doorvaani

import com.doorvaani.domain.repository.FakeBlockedNumberRepository
import com.doorvaani.domain.repository.FakeContactRepository
import com.doorvaani.domain.repository.FakePreferencesRepository
import com.doorvaani.domain.repository.FakeRecentsRepository
import com.doorvaani.domain.repository.FakeVaultRepository
import com.doorvaani.platform.RecordingCoordinator

object TestReset {
    fun all() {
        FakeContactRepository.resetForTesting()
        FakeRecentsRepository.resetForTesting()
        FakePreferencesRepository.resetForTesting()
        FakeBlockedNumberRepository.resetForTesting()
        FakeVaultRepository.clearForTesting()
        RecordingCoordinator.reset()
    }
}
