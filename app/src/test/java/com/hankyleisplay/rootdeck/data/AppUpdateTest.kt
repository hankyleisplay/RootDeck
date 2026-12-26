package com.hankyleisplay.rootdeck.data

import com.hankyleisplay.rootdeck.data.preferences.InMemorySettingsRepository
import com.hankyleisplay.rootdeck.data.update.AppUpdater
import com.hankyleisplay.rootdeck.data.update.AppUpdateVerifier
import com.hankyleisplay.rootdeck.data.update.AppVersionComparator
import com.hankyleisplay.rootdeck.data.update.GitHubReleaseParser
import com.hankyleisplay.rootdeck.data.update.Sha256SumsParser
import com.hankyleisplay.rootdeck.data.update.UpdateUrlPolicy
import com.hankyleisplay.rootdeck.domain.model.AppSettings
import com.hankyleisplay.rootdeck.domain.model.OperationResult
import com.hankyleisplay.rootdeck.domain.model.ReleaseInfo
import com.hankyleisplay.rootdeck.domain.model.UpdateCheckResult
import com.hankyleisplay.rootdeck.domain.model.UpdateDownloadProgress
import com.hankyleisplay.rootdeck.ui.state.UpdateStatusFeedback
import com.hankyleisplay.rootdeck.ui.state.UpdateViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AppUpdateTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class FakeAppUpdater(
        var checkResult: UpdateCheckResult,
        var canInstall: Boolean = true,
    ) : AppUpdater {
        var checkCalls = 0
        var downloadCalls = 0
        var launchCalls = 0

        override suspend fun checkLatestRelease(currentVersionName: String): UpdateCheckResult {
            checkCalls++
            return checkResult
        }

        override suspend fun downloadAndVerify(
            release: ReleaseInfo,
            currentVersionCode: Long,
            onProgress: (UpdateDownloadProgress) -> Unit,
        ): UpdateDownloadProgress {
            downloadCalls++
            val verified = UpdateDownloadProgress.Verified(
                apkPath = "/cache/apk_updates/RootDeck-${release.versionName}.apk",
                sha256 = "a".repeat(64),
                certSha256 = AppUpdateVerifier.OFFICIAL_SIGNING_CERT_SHA256,
            )
            onProgress(UpdateDownloadProgress.Verifying)
            return verified
        }

        override fun canRequestPackageInstalls(): Boolean = canInstall
        override fun launchInstaller(apkPath: String): OperationResult {
            launchCalls++
            return OperationResult(success = true)
        }
        override fun openUnknownSourcesSettings(): OperationResult = OperationResult(success = true)
    }

    @Test
    fun versionComparatorHandlesTagsAndPrereleases() {
        assertTrue(AppVersionComparator.isNewer("v0.2.3", "0.2.2"))
        assertTrue(AppVersionComparator.isNewer("v1.0.0", "0.9.9"))
        assertFalse(AppVersionComparator.isNewer("v0.2.2", "0.2.2"))
        assertFalse(AppVersionComparator.isNewer("v0.2.1", "0.2.2"))
        assertTrue(AppVersionComparator.isNewer("v0.2.3", "0.2.3-rc1"))
        assertFalse(AppVersionComparator.isNewer("v0.2.3-rc1", "0.2.3"))
        assertFalse(AppVersionComparator.isNewer("invalid", "0.2.2"))
    }

    @Test
    fun releaseParserExtractsAssetsAndRejectsDraftsAndPrereleases() {
        val json = """
            {
              "tag_name": "v0.2.3",
              "name": "RootDeck v0.2.3",
              "draft": false,
              "prerelease": false,
              "html_url": "https://github.com/hankyleisplay/RootDeck/releases/tag/v0.2.3",
              "body": "## 新功能\n- 支援自動更新\n\n\n- 完整繁中說明",
              "assets": [
                {
                  "name": "RootDeck-v0.2.3.apk",
                  "size": 43360625,
                  "browser_download_url": "https://github.com/hankyleisplay/RootDeck/releases/download/v0.2.3/RootDeck-v0.2.3.apk"
                },
                {
                  "name": "SHA256SUMS.txt",
                  "size": 86,
                  "browser_download_url": "https://github.com/hankyleisplay/RootDeck/releases/download/v0.2.3/SHA256SUMS.txt"
                }
              ]
            }
        """.trimIndent()

        val release = GitHubReleaseParser.parseLatestRelease(json)
        assertNotNull(release)
        assertEquals("v0.2.3", release!!.tagName)
        assertEquals("0.2.3", release.versionName)
        assertEquals("RootDeck-v0.2.3.apk", release.apkAssetName)
        assertEquals(43360625L, release.apkSizeBytes)
        assertNotNull(release.checksumsDownloadUrl)
        assertTrue(release.releaseNotesSummary.contains("支援自動更新"))

        assertNull(GitHubReleaseParser.parseLatestRelease(json.replace("\"draft\": false", "\"draft\": true")))
        assertNull(GitHubReleaseParser.parseLatestRelease(json.replace("\"prerelease\": false", "\"prerelease\": true")))
        assertNull(GitHubReleaseParser.parseLatestRelease("{broken"))
    }

    @Test
    fun urlPolicyAndSha256SumsAndVerifierEnforceSecurityInvariants() {
        assertTrue(UpdateUrlPolicy.isAllowedDownloadUrl("https://api.github.com/repos/hankyleisplay/RootDeck/releases/latest"))
        assertTrue(UpdateUrlPolicy.isAllowedDownloadUrl("https://github.com/hankyleisplay/RootDeck/releases/download/v0.2.3/RootDeck-v0.2.3.apk"))
        assertTrue(UpdateUrlPolicy.isAllowedDownloadUrl("https://objects.githubusercontent.com/some/path"))
        assertFalse(UpdateUrlPolicy.isAllowedDownloadUrl("http://github.com/hankyleisplay/RootDeck/releases/download/v0.2.3/app.apk"))
        assertFalse(UpdateUrlPolicy.isAllowedDownloadUrl("https://evil.example.com/RootDeck.apk"))

        val digest = "01f70a47b0d02b13b43a5580e5700d878350631f220a0c9cd081fc49d81be613"
        val sums = "$digest  RootDeck-v0.2.3.apk\n"
        assertEquals(digest, Sha256SumsParser.findDigestForAsset(sums, "RootDeck-v0.2.3.apk"))
        assertNull(Sha256SumsParser.findDigestForAsset(sums, "Other.apk"))

        assertTrue(AppUpdateVerifier.verifySha256(digest.uppercase(), digest))
        assertFalse(AppUpdateVerifier.verifySha256("f".repeat(64), digest))
        assertFalse(AppUpdateVerifier.verifySha256("short", digest))

        assertTrue(
            AppUpdateVerifier.verifyCertificateFingerprint(
                listOf(AppUpdateVerifier.OFFICIAL_SIGNING_CERT_SHA256),
            ),
        )
        assertFalse(AppUpdateVerifier.verifyCertificateFingerprint(listOf("0".repeat(64))))
        assertFalse(
            AppUpdateVerifier.verifyCertificateFingerprint(
                listOf(AppUpdateVerifier.OFFICIAL_SIGNING_CERT_SHA256, AppUpdateVerifier.OFFICIAL_SIGNING_CERT_SHA256),
            ),
        )
    }

    @Test
    fun updateViewModelRespects24HourThrottleAutoSettingSilentFailureAndUserConfirm() = runTest {
        val sampleRelease = ReleaseInfo(
            tagName = "v0.2.3",
            versionName = "0.2.3",
            title = "RootDeck v0.2.3",
            releaseNotes = "Notes",
            releaseNotesSummary = "Notes",
            htmlUrl = "https://github.com/hankyleisplay/RootDeck/releases/tag/v0.2.3",
            apkAssetName = "RootDeck-v0.2.3.apk",
            apkDownloadUrl = "https://github.com/hankyleisplay/RootDeck/releases/download/v0.2.3/RootDeck-v0.2.3.apk",
            apkSizeBytes = 1000L,
            checksumsDownloadUrl = "https://github.com/hankyleisplay/RootDeck/releases/download/v0.2.3/SHA256SUMS.txt",
        )
        val now = 1_800_000_000_000L
        val updater = FakeAppUpdater(UpdateCheckResult.UpdateAvailable(sampleRelease))

        // Disabled auto-check skips startup check
        val disabledVm = UpdateViewModel(
            updater,
            InMemorySettingsRepository(AppSettings(autoCheckUpdates = false)),
            "0.2.2",
            4L,
            clockEpochMs = { now },
        )
        disabledVm.checkOnStartupIfDue()
        advanceUntilIdle()
        assertEquals(0, updater.checkCalls)

        // Within 24h window skips startup check
        val throttledVm = UpdateViewModel(
            updater,
            InMemorySettingsRepository(AppSettings(autoCheckUpdates = true, lastUpdateCheckEpochMs = now - 1000L)),
            "0.2.2",
            4L,
            clockEpochMs = { now },
        )
        throttledVm.checkOnStartupIfDue()
        advanceUntilIdle()
        assertEquals(0, updater.checkCalls)

        // Silent startup failure produces no error message
        val failUpdater = FakeAppUpdater(UpdateCheckResult.Failed("offline"))
        val failVm = UpdateViewModel(
            failUpdater,
            InMemorySettingsRepository(AppSettings(autoCheckUpdates = true, lastUpdateCheckEpochMs = 0L)),
            "0.2.2",
            4L,
            clockEpochMs = { now },
        )
        failVm.checkOnStartupIfDue()
        advanceUntilIdle()
        assertEquals(1, failUpdater.checkCalls)
        assertEquals(UpdateStatusFeedback.Idle, failVm.uiState.value.statusFeedback)

        // Due startup check finds update, never auto-downloads until user confirms
        val settingsRepo = InMemorySettingsRepository(AppSettings(autoCheckUpdates = true, lastUpdateCheckEpochMs = 0L))
        val vm = UpdateViewModel(updater, settingsRepo, "0.2.2", 4L, clockEpochMs = { now })
        vm.checkOnStartupIfDue()
        advanceUntilIdle()
        assertEquals(sampleRelease, vm.uiState.value.availableRelease)
        assertEquals(0, updater.downloadCalls)
        assertEquals(now, settingsRepo.observeSettings().value.lastUpdateCheckEpochMs)

        // User confirms download; permission missing sets needsInstallPermission
        updater.canInstall = false
        vm.startDownloadAndVerify()
        advanceUntilIdle()
        assertEquals(1, updater.downloadCalls)
        assertTrue(vm.uiState.value.needsInstallPermission)
        assertEquals(0, updater.launchCalls)

        // Permission granted -> launches installer
        updater.canInstall = true
        vm.installVerifiedApk()
        assertFalse(vm.uiState.value.needsInstallPermission)
        assertEquals(1, updater.launchCalls)
    }
}
