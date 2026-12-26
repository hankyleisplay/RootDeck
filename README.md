<div align="center">

# RootDeck

**現代化的 Android Root 管理器前端 · Material 3 深藍 + 青色設計**  
*A local-first, privacy-respecting, open-source Android Root manager built with Kotlin & Jetpack Compose.*

[![Latest Release](https://img.shields.io/github/v/release/hankyleisplay/RootDeck?color=22d3ee&label=Release)](https://github.com/hankyleisplay/RootDeck/releases/latest)
[![CI](https://github.com/hankyleisplay/RootDeck/actions/workflows/ci.yml/badge.svg)](https://github.com/hankyleisplay/RootDeck/actions/workflows/ci.yml)
[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-047857.svg)](LICENSE)
![Platform](https://img.shields.io/badge/Android-10%2B%20(API%2029%2B)-0d1526)
![Stack](https://img.shields.io/badge/Kotlin-Jetpack%20Compose%20M3-22d3ee)

[下載最新版本](https://github.com/hankyleisplay/RootDeck/releases/latest) · [支援的 Root 方案](#-支援的-root-方案) · [功能截圖](#-功能截圖) · [安全與架構](#-安全防護與架構設計) · [開發路線圖](#-開發路線圖)

</div>

---

## 💡 核心原則

與 **Aether 系列**專案一致：

- **本機優先（Local-First）**：所有偵測、模組與權限操作皆直接於裝置本機執行。
- **隱私至上（Privacy）**：**無 `INTERNET` 網路權限**、無廣告、無遙測、無追蹤；僅宣告 `QUERY_ALL_PACKAGES` 用於本機解析已授權 App 的真實名稱與圖示。
- **開源自由（Open Source）**：採用 GNU GPL v3.0 授權。
- **繁體中文優先**：預設繁體中文（台灣）介面，支援即時切換 English。
- **深色優先設計**：Material 3 深藍（`#080E1A`）+ 青色（`#22D3EE`）視覺語言，支援淺色與跟隨系統主題。

---

## 🛡️ 支援的 Root 方案

| 方案 | 狀態偵測 | 模組列表 / 啟停 / 標記移除 | 模組 ZIP 安裝 | 超級使用者權限 |
| :--- | :---: | :---: | :---: | :--- |
| **Magisk** | ✅ `magisk -v` | ✅ `/data/adb/modules` | ✅ `magisk --install-module` | ✅ 讀寫 `/data/adb/magisk.db` |
| **KernelSU** | ✅ `ksud` / `/data/adb/ksu` | ✅ `/data/adb/modules` | ✅ `ksud module install` | 🔎 唯讀清單（依 `ksud` 版本支援） |
| **APatch** | ✅ `apd` / `/data/adb/ap` | ✅ `/data/adb/modules` | ✅ `apd module install` | ℹ️ 請於 APatch 管理器操作 |
| **無 Root / 未授權** | ⚠️ 優雅降級 | — | — | 可一鍵切換至 **Mock 展示模式** 體驗 UI |

---

## 🎨 設計概念圖

> 註：`docs/design/concept.png` 為依 Material 3 深藍 + 青色規格繪製的概念示意圖，可隨時替換為原始設計稿。

<p align="center">
  <img src="docs/design/concept.png" alt="RootDeck Material 3 Design Concept" width="100%" />
</p>

---

## 📸 功能截圖（v0.2.0）

以下截圖由 **Roborazzi + Robolectric Native Graphics** 直接渲染 Jetpack Compose 實際畫面產出：

<table>
  <tr>
    <td align="center" width="33%">
      <strong>首頁儀表板（深色模式）</strong><br /><br />
      <img src="docs/screenshots/dashboard-dark.png" alt="Dashboard Dark Mode" />
    </td>
    <td align="center" width="33%">
      <strong>首頁儀表板（淺色模式）</strong><br /><br />
      <img src="docs/screenshots/dashboard-light.png" alt="Dashboard Light Mode" />
    </td>
    <td align="center" width="33%">
      <strong>無 Root 降級引導畫面</strong><br /><br />
      <img src="docs/screenshots/dashboard-noroot.png" alt="No Root Degradation Screen" />
    </td>
  </tr>
  <tr>
    <td align="center" width="33%">
      <strong>模組管理（啟停／標記移除／安裝 ZIP）</strong><br /><br />
      <img src="docs/screenshots/modules-dark.png" alt="Modules Screen" />
    </td>
    <td align="center" width="33%">
      <strong>超級使用者權限</strong><br /><br />
      <img src="docs/screenshots/superuser-dark.png" alt="Superuser Screen" />
    </td>
    <td align="center" width="33%">
      <strong>設定頁（執行模式／主題／語言）</strong><br /><br />
      <img src="docs/screenshots/settings-dark.png" alt="Settings Screen" />
    </td>
  </tr>
</table>

---

## ✨ v0.2.0 真實功能總覽

1. **Root 偵測與授權**：啟動自動執行 `su -c id`，真實區分已授權、未授權、無 Root，偵測 Magisk / KernelSU / APatch 版本與本機 SELinux / Zygisk / DenyList 狀態。
2. **真實裝置資訊**：讀取 Android `Build` 與 `Os.uname().release`，即使未取得 Root 也能顯示真實機型、Android 版本、核心版本、安全修補日期與 ABI。
3. **真實模組管理**：
   - 解析 `/data/adb/modules/*/module.prop` 列出真實模組（id、name、version、author、description、大小）。
   - 啟用／停用透過建立或刪除 `disable` 檔案，並標記「重啟後生效」。
   - 移除模組透過建立 `remove` 標記檔（支援「取消移除」與確認對話框），由 Magisk / KernelSU / APatch 於下次重啟後清除，**絕不直接 `rm -rf` 刪除目錄**。
   - 安裝模組 ZIP 透過 Android SAF 選檔器與快取暫存驗證，支援 `magisk --install-module` / `ksud module install` / `apd module install` 並顯示即時輸出日誌。
4. **真實超級使用者權限**：Magisk 直接讀寫 `/data/adb/magisk.db` `policies` 表；KernelSU 依 CLI 能力顯示唯讀清單與提示；App 名稱與圖示皆透過 `PackageManager` 即時解析。
5. **真實快速操作**：重新啟動、軟重啟（`setprop ctl.restart zygote`）、Recovery、Bootloader 全部附帶紅色確認對話框與錯誤回報。
6. **無 Root 優雅降級 & Mock 展示模式**：偵測不到 Root 時清楚顯示說明（需要 Magisk / KernelSU / APatch），不會假裝功能可用；使用者可隨時在首頁或設定切換為「Mock 展示模式」。

---

## 🔐 安全防護與架構設計

所有 `su` 指令皆集中於 [`RootShell.kt`](app/src/main/java/com/hankyleisplay/rootdeck/data/root/RootShell.kt)，採 **Sealed Interface 白名單設計**：

- **零任意字串執行**：不暴露任何 `exec(rawString)` API。
- **嚴格輸入驗證**：`ValidModuleId` 禁止 `..`、`/`、空白與 shell 特殊字元；`ValidStagedZipPath` 僅允許 App 快取 `module_staging/module_<uuid>.zip` 並驗證 ZIP 魔術位元組（`PK\x03\x04`）。
- **明確錯誤回報**：所有 `su` 逾時（預設 15s、安裝 120s）與失敗原因皆回傳至 UI Snackbar 或對話框，絕不默默失敗。
- **可切換資料層**：透過 `Switchable*Repository` 在執行期間無縫切換 `Real*` 與 `Mock*` 實作。

```text
app/src/main/java/com/hankyleisplay/rootdeck/
├── AppContainer.kt                    # 手動 DI 容器（Real / Mock / NoRootPreview）
├── MainActivity.kt                    # Edge-to-Edge 啟動入口
├── domain/
│   ├── model/                         # RootStatus, RootAccessState, DeviceInfo, RootModule, SuperuserApp
│   └── repository/                    # RootSystem / Module / Superuser / Settings Repository 介面
├── data/
│   ├── root/                          # RootShell 白名單, ModulePropParser, PoliciesParser, Real* & Switchable* Repo, ZipStagingHelper
│   ├── mock/                          # MockDataSource 與 Mock*Repository（展示模式）
│   └── preferences/                   # SharedPreferences / InMemory SettingsRepository
└── ui/
    ├── theme/                         # Deep Navy + Cyan 深色 / Arctic Blue 淺色 Material 3 主題
    ├── i18n/                          # 繁體中文 / English 介面字串
    ├── state/                         # Dashboard / Modules / Superuser / Settings ViewModel
    ├── components/                    # NoRootDegradationCard, MockModeBanner, NoticeBanner, DeckCard
    ├── screens/                       # DashboardScreen, ModulesScreen, SuperuserScreen, SettingsScreen
    └── RootDeckApp.kt                 # 底部導覽列、SAF ZIP 選擇器與全域 Snackbar
```

---

## 🗺️ 開發路線圖

- [x] **v0.1.0**：Material 3 深藍 + 青色 UI 原型、Mock 資料分離、單元測試、Roborazzi 截圖、GitHub Release APK
- [x] **v0.2.0**：真實 Root 偵測（Magisk / KernelSU / APatch）、`/data/adb/modules` 讀寫與 ZIP 安裝、Magisk `policies` DB 與 KernelSU 唯讀支援、白名單 `RootShell`、無 Root 優雅降級
- [ ] **未來規劃**：Magisk DenyList 檢視與編輯、模組更新檢查、正式獨立 Release Keystore 簽章

---

## 🧪 建置、測試與發布規範

### 需求
- JDK 21
- Android SDK 35（Build-Tools 35.0.0）
- 目標裝置：Android 10+（API 29+）

### 常用指令

```bash
# 執行單元測試（含白名單驗證、module.prop/policies 解析、Real/Mock Repository 與 ViewModel）
./gradlew :app:testDebugUnitTest --no-daemon

# 驗證 Roborazzi 視覺截圖回歸（對應 docs/screenshots/*.png）
./gradlew :app:verifyRoborazziDebug --no-daemon

# 重新錄製功能截圖
./gradlew :app:recordRoborazziDebug --no-daemon

# 建置 Debug / Release APK
./gradlew :app:assembleDebug :app:assembleRelease --no-daemon
```

### 發布規範

每次推送 `v*` 標籤觸發 GitHub Actions 發布前，必須提供完整的繁體中文 Release notes 檔案 `docs/releases/vX.Y.Z.md`，並包含「新功能」、「修復」、「改進」、「下載與更新」、「已知問題」五個區段；**缺檔或內容不完整時 CI 會自動中止發布**。

---

## 📄 授權

本專案採用 [GNU General Public License v3.0 (GPL-3.0)](LICENSE) 授權。
