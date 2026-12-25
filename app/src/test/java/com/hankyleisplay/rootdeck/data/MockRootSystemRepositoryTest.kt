package com.hankyleisplay.rootdeck.data

import com.hankyleisplay.rootdeck.data.mock.MockRootDataSource
import com.hankyleisplay.rootdeck.data.mock.MockRootSystemRepository
import com.hankyleisplay.rootdeck.domain.model.QuickActionType
import com.hankyleisplay.rootdeck.domain.model.RootBackend
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MockRootSystemRepositoryTest {

    @Test
    fun initialStateProvidesExpectedMockSnapshot() {
        val repo = MockRootSystemRepository()
        val status = repo.observeRootStatus().value
        val device = repo.observeDeviceInfo().value
        val integrity = repo.observeSystemIntegrity().value

        assertTrue(status.isRooted)
        assertEquals(RootBackend.KERNEL_SU, status.backend)
        assertEquals("Pixel 9 Pro", device.model)
        assertEquals("15", device.androidVersion)
        assertEquals(35, device.apiLevel)
        assertEquals(2, integrity.passedPlayIntegrityCount)
        assertTrue(integrity.basicIntegrity)
        assertTrue(integrity.deviceIntegrity)
        assertTrue(integrity.zygiskActive)
        assertTrue(integrity.selinuxEnforcing)
    }

    @Test
    fun refreshStatusUpdatesTimestampFromClock() = runTest {
        var now = MockRootDataSource.DEFAULT_CHECKED_EPOCH_MS + 60_000L
        val repo = MockRootSystemRepository(clockEpochMs = { now })

        val refreshed = repo.refreshStatus()
        assertEquals(now, refreshed.lastCheckedEpochMs)
        assertEquals(now, repo.observeRootStatus().value.lastCheckedEpochMs)

        now += 30_000L
        val refreshedAgain = repo.refreshStatus()
        assertEquals(now, refreshedAgain.lastCheckedEpochMs)
    }

    @Test
    fun executeQuickActionAlwaysReturnsMockExecutionResult() = runTest {
        val fixedTime = 1_800_000_000_000L
        val repo = MockRootSystemRepository(clockEpochMs = { fixedTime })

        QuickActionType.entries.forEach { action ->
            val result = repo.executeQuickAction(action)
            assertEquals(action, result.action)
            assertTrue(result.executedInMockMode)
            assertEquals(fixedTime, result.timestampEpochMs)
        }
    }
}
