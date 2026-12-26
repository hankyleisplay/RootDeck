package com.hankyleisplay.rootdeck.data

import com.hankyleisplay.rootdeck.data.mock.MockModuleRepository
import com.hankyleisplay.rootdeck.domain.model.ModuleFilter
import com.hankyleisplay.rootdeck.domain.model.filterModules
import com.hankyleisplay.rootdeck.domain.model.formatByteSize
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MockModuleRepositoryTest {

    @Test
    fun setModuleEnabledUpdatesStateAndPendingRebootFlag() = runTest {
        val repo = MockModuleRepository()
        val initial = repo.observeModules().value.first { it.id == "zygisk_next" }
        assertTrue(initial.isEnabled)
        assertFalse(initial.pendingReboot)

        val updated = repo.setModuleEnabled("zygisk_next", enabled = false)
        assertTrue(updated.success)

        val afterDisable = repo.observeModules().value.first { it.id == "zygisk_next" }
        assertFalse(afterDisable.isEnabled)
        assertTrue(afterDisable.pendingReboot)

        repo.setModuleEnabled("zygisk_next", enabled = true)
        val afterReEnable = repo.observeModules().value.first { it.id == "zygisk_next" }
        assertTrue(afterReEnable.isEnabled)
        assertFalse(afterReEnable.pendingReboot)
    }

    @Test
    fun setModuleMarkedForRemovalUpdatesStateAndPendingRebootFlag() = runTest {
        val repo = MockModuleRepository()
        val markRes = repo.setModuleMarkedForRemoval("tricky_store", marked = true)
        assertTrue(markRes.success)
        val afterMark = repo.observeModules().value.first { it.id == "tricky_store" }
        assertTrue(afterMark.isMarkedForRemoval)
        assertTrue(afterMark.pendingReboot)

        val undoRes = repo.setModuleMarkedForRemoval("tricky_store", marked = false)
        assertTrue(undoRes.success)
        val afterUndo = repo.observeModules().value.first { it.id == "tricky_store" }
        assertFalse(afterUndo.isMarkedForRemoval)
        assertFalse(afterUndo.pendingReboot)
    }

    @Test
    fun setModuleEnabledReturnsFailureForUnknownModule() = runTest {
        val repo = MockModuleRepository()
        val snapshotBefore = repo.observeModules().value

        val updated = repo.setModuleEnabled("does_not_exist", enabled = false)
        assertFalse(updated.success)
        assertEquals(snapshotBefore, repo.observeModules().value)
    }

    @Test
    fun resetMockStateRestoresInitialList() = runTest {
        val repo = MockModuleRepository()
        val initial = repo.observeModules().value
        repo.setModuleEnabled("tricky_store", enabled = true)
        assertTrue(repo.observeModules().value.first { it.id == "tricky_store" }.isEnabled)

        repo.resetMockState()
        assertEquals(initial, repo.observeModules().value)
    }

    @Test
    fun filterModulesSupportsStatusAndCaseInsensitiveQueries() {
        val repo = MockModuleRepository()
        val all = repo.observeModules().value

        assertEquals(7, filterModules(all, "", ModuleFilter.ALL).size)
        assertEquals(5, filterModules(all, "", ModuleFilter.ENABLED).size)
        assertEquals(2, filterModules(all, "", ModuleFilter.DISABLED).size)

        val byTag = filterModules(all, "KEYSTORE", ModuleFilter.DISABLED)
        assertEquals(listOf("tricky_store"), byTag.map { it.id })

        val byZhDesc = filterModules(all, "繁體中文", ModuleFilter.ENABLED)
        assertEquals(listOf("font_noto_tc"), byZhDesc.map { it.id })

        val byAuthor = filterModules(all, "chiteroman", ModuleFilter.ALL)
        assertEquals(listOf("play_integrity_fix"), byAuthor.map { it.id })

        val unmatched = filterModules(all, "nonexistent_xyz", ModuleFilter.ALL)
        assertTrue(unmatched.isEmpty())
    }

    @Test
    fun formatByteSizeFormatsExpectedUnits() {
        assertEquals("0 B", formatByteSize(0L))
        assertEquals("0 B", formatByteSize(-10L))
        assertEquals("512 B", formatByteSize(512L))
        assertEquals("1.5 KB", formatByteSize(1536L))
        assertEquals("180 KB", formatByteSize(184_320L))
        assertEquals("1.2 MB", formatByteSize(1_258_291L))
        assertEquals("6.4 MB", formatByteSize(6_710_886L))
        assertEquals("1.50 GB", formatByteSize(1_610_612_736L))
    }
}
