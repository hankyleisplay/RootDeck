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

> **v0.2.1 重要升級提示**：本版本起已啟用**正式獨立 Keystore 簽章**。從 `v0.1.0` / `v0.2.0`（預覽 Debug 簽章）升級時，**請先移除舊版 App 再安裝 `RootDeck-v0.2.1.apk`**。

---

## 💡 核心原則

與 **Aether 系列**專案一致：

- **本機優先（Local-First）**：所有偵測、模組與權限操作皆直接於裝置本機執行。
- **隱私至上（Privacy）**：**無 `INTERNET` 網路權限**、無廣告、無遙測、無追蹤；僅宣告 `QUERY_ALL_PACKAGES` 用於本機解析已授權 App 的真實名稱、圖示與 KernelSU `profile get` 查詢。
- **開源自由（Open Source）**：採用 GNU GPL v3.0 授權。
- **繁體中文優先**：預設繁體中文（台灣）介面，支援即時切換 English。
- **深色優先設計**：Material 3 深藍（`#080E1A`）+ 青色（`#22D3EE`）視覺語言，支援淺色與跟隨系統主題。

---

## 🛡️ 支援的 Root 方案

RootDeck 採 **對稱式主動證據偵測**（交叉驗證 `su -v`、SELinux context、`magiskd` socket、`ksud debug version` kernel UAPI、`ksud profile get <self>` 與 APatch `package_config`），而非僅判斷 binary 或 `/data/adb/*` 目錄是否存在：

| 方案 | 主動偵測 | 模組列表 / 啟停 / 標記移除 | 模組 ZIP 安裝 | 超級使用者權限 |
| :--- | :---: | :---: | :---: | :--- |
| **Magisk** | ✅ `su -v` / `u:r:magisk` / `magiskd` | ✅ `/data/adb/modules` | ✅ `magisk --install-module` | ✅ 讀寫 `/data/adb/magisk.db` |
| **KernelSU / KernelSU-Next** | ✅ `su -v` / kernel UAPI / `allow_su` | ✅ `/data/adb/modules` | ✅ `ksud module install` | 🔎 唯讀（`ksud profile get <pkg>` JSON 批次查詢） |
| **APatch** | ✅ `su -v` / `package_config` | ✅ `/data/adb/modules` | ✅ `apd module install` | ℹ️ 請於 APatch 管理器操作 |
| **無法判定（衝突／無證據）** | ⚠️ 顯示診斷資訊 | ⚠️ 僅供檢視 | 🚫 自動停用 | 🚫 唯讀（避免寫錯資料庫） |
| **未授權 / 無 Root** | ⚠️ 區分狀態引導 | — | — | 60s 主動請求流程；可一鍵切換 **Mock 展示模式** |

---

## 🎨 設計概念圖

> 註：`docs/design/concept.png` 為依 Material 3 深藍 + 青色規格繪製的概念示意圖，可隨時替換為原始設計稿。

<p align="center">
  <img src="docs/design/concept.png" alt="RootDeck Material 3 Design Concept" width="100%" />
</p>

---

## 📸 功能截圖（v0.2.1）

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

## ✨ 功能總覽（v0.2.1）

1. **主動 Root 權限請求與 60 秒授權等待**：首次啟動顯示「需要 Root 權限」卡片與「請求 Root 權限」按鈕；清楚區分等待中、授權逾時（60s）、拒絕（記住狀態不重複彈窗）、找不到 `su` 與需至 KernelSU/APatch 管理器手動授權；授權成功後自動更新狀態、模組與權限清單。
2. **精準主動後端偵測（修正雙 Root 殘留誤判）**：依 `RootBackendDetector` 交叉驗證目前實際提供 `su` 的方案，避免 WSA-Next 等多方案共存環境誤判；衝突時顯示「無法判定」與可展開診斷資訊，並自動停用 ZIP 安裝與授權寫入。
3. **真實裝置資訊**：讀取 Android `Build` 與 `Os.uname().release`，即使未取得 Root 也能顯示真實機型、Android 版本、核心版本、安全修補日期與 ABI。
4. **真實模組管理**：
   - 解析 `/data/adb/modules/*/module.prop` 列出真實模組（id、name、version、author、description、大小）。
   - 啟用／停用透過建立或刪除 `disable` 檔案，並標記「重啟後生效」。
   - 移除模組透過建立 `remove` 標記檔（支援「取消移除」與確認對話框），由 Magisk / KernelSU / APatch 於下次重啟後清除，**絕不直接 `rm -rf` 刪除目錄**。
   - 安裝模組 ZIP 透過 Android SAF 選檔器與快取暫存驗證，支援 `magisk --install-module` / `ksud module install` / `apd module install` 並顯示完整安裝輸出。
5. **真實超級使用者權限**：
   - **Magisk**：直接讀寫 `/data/adb/magisk.db` `policies` 表。
   - **KernelSU / KernelSU-Next**：改採官方 `ksud profile get <package>`（移除不存在的 `profile list` / `allowlist list`），保證包含已授權的 RootDeck（計數不再誤顯示為 0），不支援時優雅顯示繁中提示並將原始錯誤收納於可展開診斷資訊。
   - **APatch**：清楚引導至 APatch 管理器操作。
6. **真實快速操作**：重新啟動、軟重啟（`setprop ctl.restart zygote`）、Recovery、Bootloader 全部附帶紅色確認對話框與錯誤回報。

---

## 🔐 安全防護與架構設計

所有 `su` 指令皆集中於 [`RootShell.kt`](app/src/main/java/com/hankyleisplay/rootdeck/data/root/RootShell.kt)，採 **Sealed Interface 白名單設計**：

- **零任意字串執行**：不暴露任何 `exec(rawString)` API。
- **嚴格輸入驗證**：`ValidModuleId` 禁止 `..`、`/`、空白與 shell 特殊字元；`ValidPackageName` 嚴格限制 Android 套件名格式；`ValidStagedZipPath` 僅允許 App 快取 `module_staging/module_<uuid>.zip` 並驗證 ZIP 魔術位元組（`PK\x03\x04`）。
- **後端保護鎖**：後端判定為 `INDETERMINATE` 時，指令層同步封鎖 ZIP 安裝並停用授權修改。
- **明確逾時與錯誤回報**：主動請求 Root 使用 60 秒逾時；批次 `ksud profile get` 45 秒；安裝 ZIP 120 秒；一般指令 15 秒。

```text
app/src/main/java/com/hankyleisplay/rootdeck/
├── AppContainer.kt                    # 手動 DI 容器（Real / Mock / NoRootPreview）
├── MainActivity.kt                    # Edge-to-Edge 啟動入口
├── domain/
│   ├── model/                         # RootStatus, RootAccessState, DeviceInfo, RootModule, SuperuserApp
│   └── repository/                    # RootSystem / Module / Superuser / Settings Repository 介面
├── data/
│   ├── root/                          # RootShell 白名單, RootBackendDetector, PoliciesParser, Real* & Switchable* Repo
│   ├── mock/                          # MockDataSource 與 Mock*Repository（展示模式）
│   └── preferences/                   # SharedPreferences / InMemory SettingsRepository（含授權歷史記憶）
└── ui/
    ├── theme/                         # Deep Navy + Cyan 深色 / Arctic Blue 淺色 Material 3 主題
    ├── i18n/                          # 繁體中文 / English 介面字串
    ├── state/                         # Dashboard / Modules / Superuser / Settings ViewModel
    ├── components/                    # NoRootDegradationCard, ExpandableDiagnosticsSection, NoticeBanner, DeckCard
    ├── screens/                       # DashboardScreen, ModulesScreen, SuperuserScreen, SettingsScreen
    └── RootDeckApp.kt                 # 底部導覽列、SAF ZIP 選擇器與全域 Snackbar
```

---

## 🗺️ 開發路線圖

- [x] **v0.1.0**：Material 3 深藍 + 青色 UI 原型、Mock 資料分離、單元測試、Roborazzi 截圖、GitHub Release APK
- [x] **v0.2.0**：真實 Root 偵測、`/data/adb/modules` 讀寫與 ZIP 安裝、Magisk `policies` DB、白名單 `RootShell`、無 Root 優雅降級
- [x] **v0.2.1**：WSA-Next 實測修正（對稱式主動後端偵測、`ksud profile get` 官方介面、主動 60s Root 請求 UX、正式獨立 Keystore 簽章）
- [ ] **未來規劃**：Magisk DenyList 檢視與編輯、模組更新檢查、KernelSU / APatch UAPI 進階整合

---

## 🧪 建置、測試與發布規範

### 需求
- JDK 21
- Android SDK 35（Build-Tools 35.0.0）
- 目標裝置：Android 10+（API 29+）

### 常用指令

```bash
# 執行單元測試
./gradlew :app:testDebugUnitTest --no-daemon

# 驗證 Roborazzi 視覺截圖回歸（對應 docs/screenshots/*.png）
./gradlew :app:verifyRoborazziDebug --no-daemon

# 重新錄製功能截圖
./gradlew :app:recordRoborazziDebug --no-daemon

# 建置 Debug / Release APK
./gradlew :app:assembleDebug :app:assembleRelease --no-daemon
```

### 發布規範

每次推送 `v*` 標籤觸發 GitHub Actions 發布前：
1. 必須提供完整的繁體中文 Release notes 檔案 `docs/releases/vX.Y.Z.md`，包含「新功能」、「修復」、「改進」、「下載與更新」、「已知問題」五個區段。
2. 正式標籤發布強制驗證 `ANDROID_KEYSTORE_BASE64`、`ANDROID_KEYSTORE_PASSWORD`、`ANDROID_KEY_ALIAS`、`ANDROID_KEY_PASSWORD` Secrets，且 `apksigner verify --verbose --print-certs` 不得出現 `CN=Android Debug`。

---

## 📄 授權

本專案採用 [GNU General Public License v3.0 (GPL-3.0)](LICENSE) 授權。
