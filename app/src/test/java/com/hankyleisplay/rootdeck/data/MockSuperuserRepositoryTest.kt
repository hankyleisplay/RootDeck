package com.hankyleisplay.rootdeck.data

import com.hankyleisplay.rootdeck.data.mock.MockSuperuserRepository
import com.hankyleisplay.rootdeck.domain.model.SuPolicy
import com.hankyleisplay.rootdeck.domain.model.filterSuperuserApps
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MockSuperuserRepositoryTest {

    @Test
    fun setPolicySwitchesAppBetweenAllowAndDeny() = runTest {
        val repo = MockSuperuserRepository()
        val initialAllow = repo.observeSuperuserApps().value.count { it.policy == SuPolicy.ALLOW }
        val initialDeny = repo.observeSuperuserApps().value.count { it.policy == SuPolicy.DENY }

        assertTrue(repo.setPolicy("com.termux", SuPolicy.DENY).success)
        val after = repo.observeSuperuserApps().value
        assertEquals(SuPolicy.DENY, after.first { it.packageName == "com.termux" }.policy)
        assertEquals(initialAllow - 1, after.count { it.policy == SuPolicy.ALLOW })
        assertEquals(initialDeny + 1, after.count { it.policy == SuPolicy.DENY })

        assertTrue(repo.setPolicy("com.termux", SuPolicy.ALLOW).success)
        assertEquals(
            SuPolicy.ALLOW,
            repo.observeSuperuserApps().value.first { it.packageName == "com.termux" }.policy,
        )
    }

    @Test
    fun setPolicyReturnsFailureForUnknownPackage() = runTest {
        val repo = MockSuperuserRepository()
        assertFalse(repo.setPolicy("com.unknown.app", SuPolicy.ALLOW).success)
    }

    @Test
    fun setLoggingUpdatesFlag() = runTest {
        val repo = MockSuperuserRepository()
        assertTrue(repo.setLogging("com.termux", false).success)
        assertFalse(
            repo.observeSuperuserApps().value.first { it.packageName == "com.termux" }.shellLoggingEnabled,
        )
        assertFalse(repo.setLogging("com.unknown.app", false).success)
    }

    @Test
    fun filterSuperuserAppsMatchesPolicyNamePackageAndUid() {
        val repo = MockSuperuserRepository()
        val all = repo.observeSuperuserApps().value

        assertEquals(6, filterSuperuserApps(all, SuPolicy.ALLOW, "").size)
        assertEquals(3, filterSuperuserApps(all, SuPolicy.DENY, "").size)

        assertEquals(
            listOf("com.termux"),
            filterSuperuserApps(all, SuPolicy.ALLOW, "TERMUX").map { it.packageName },
        )
        assertEquals(
            listOf("io.github.vvb2060.mahoshojo"),
            filterSuperuserApps(all, SuPolicy.DENY, "mahoshojo").map { it.packageName },
        )
        assertEquals(
            listOf("org.adaway"),
            filterSuperuserApps(all, SuPolicy.ALLOW, "10288").map { it.packageName },
        )
        assertTrue(filterSuperuserApps(all, SuPolicy.ALLOW, "mahoshojo").isEmpty())
    }
}
