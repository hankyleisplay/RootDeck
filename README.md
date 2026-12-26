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

> **升級提示**：`v0.2.2` 與 `v0.2.1` 共用同一把**正式獨立 Keystore 簽章**，可直接覆蓋升級（後續版本亦支援 App 內驗證更新）。若從 `v0.1.0` / `v0.2.0`（預覽 Debug 簽章）升級，請先移除舊版再安裝。

---

## 💡 核心原則與定位

**不取代官方管理器**，專注打造跨後端（Magisk / KernelSU / APatch）統一介面、流暢繁體中文 UI 與診斷工具：

- **本機優先（Local-First）**：所有 Root 偵測、模組與權限操作皆直接於裝置本機執行。
- **隱私至上（Privacy）**：零廣告、零遙測、零追蹤 SDK。`INTERNET` 權限**僅用於使用者可隨時關閉的 GitHub Releases 更新檢查**（`hankyleisplay/RootDeck`）；`REQUEST_INSTALL_PACKAGES` 僅在通過 SHA-256 與正式簽章驗證後喚起系統安裝器；`QUERY_ALL_PACKAGES` 僅用於本機解析 App 名稱、圖示與 KernelSU `profile get` 查詢。
- **開源自由（Open Source）**：採用 GNU GPL v3.0 授權。
- **繁體中文優先**：預設繁體中文（台灣）介面，支援即時切換 English。
- **深色優先設計**：Material 3 深藍（`#080E1A`）+ 青色（`#22D3EE`）視覺語言，支援淺色與跟隨系統主題。

---

## 🛡️ 支援的 Root 方案

RootDeck 採 **對稱式主動證據偵測**（交叉驗證 `su -v`、SELinux context、`magiskd` socket、`ksud debug version` kernel UAPI、`ksud profile get <self>` 與 APatch `package_config`），而非僅判斷 binary 或 `/data/adb/*` 目錄是否存在：

| 方案 | 主動偵測 / 授權引導 | 模組列表 / 啟停 / 標記移除 | 模組 ZIP 安裝 | 超級使用者權限 |
| :--- | :---: | :---: | :---: | :--- |
| **Magisk** | ✅ `su -v` / `magiskd` / 60s 主動請求彈窗 | ✅ `/data/adb/modules` | ✅ `magisk --install-module` | ✅ 讀寫 `/data/adb/magisk.db` |
| **KernelSU / KernelSU-Next** | ✅ 一鍵開啟管理器授權（Next 直達 Superuser）＋返回自動重測 | ✅ `/data/adb/modules` | ✅ `ksud module install` | 🔎 唯讀（`ksud profile get <pkg>` JSON 批次查詢） |
| **APatch** | ✅ 一鍵開啟管理器授權＋返回自動重測 | ✅ `/data/adb/modules` | ✅ `apd module install` | ℹ️ 請於 APatch 管理器操作 |
| **無法判定（衝突／無證據）** | ⚠️ 顯示可複製診斷報告 | ⚠️ 僅供檢視 | 🚫 自動停用 | 🚫 唯讀（避免寫錯資料庫） |
| **未授權 / 無 Root** | ⚠️ 區分狀態引導 | — | — | 可一鍵切換 **Mock 展示模式** |

---

## 🎨 設計概念圖

> 註：`docs/design/concept.png` 為依 Material 3 深藍 + 青色規格繪製的概念示意圖，可隨時替換為原始設計稿。

<p align="center">
  <img src="docs/design/concept.png" alt="RootDeck Material 3 Design Concept" width="100%" />
</p>

---

## 📸 功能截圖（v0.2.2）

以下截圖由 **Roborazzi + Robolectric Native Graphics** 直接渲染 Jetpack Compose 實際畫面產出：

<table>
  <tr>
    <td align="center" width="33%">
      <strong>首頁儀表板（深色模式 · 360° 滿圈）</strong><br /><br />
      <img src="docs/screenshots/dashboard-dark.png" alt="Dashboard Dark Mode" />
    </td>
    <td align="center" width="33%">
      <strong>首頁儀表板（淺色模式 · 360° 滿圈）</strong><br /><br />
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
      <strong>設定頁（執行模式／更新／主題／語言）</strong><br /><br />
      <img src="docs/screenshots/settings-dark.png" alt="Settings Screen" />
    </td>
  </tr>
</table>

---

## ✨ 功能總覽（v0.2.2）

1. **一鍵開啟管理器授權與返回自動重測**：偵測 KernelSU / KernelSU-Next / SukiSU / APatch 且 `su` 隱藏時，主按鈕直接開啟對應管理器（KernelSU-Next 直達 Superuser 分頁），返回 App 自動重新偵測並轉為 `Root Active`。Magisk 維持「請求 Root 權限」主動觸發 60s 彈窗。
2. **儀表板 360° 滿圈視覺與克制動態**：Active 顯示完整 360° 滿圈、其他狀態依等級呈現弧長（220°/130°/90°/56°）；自動精簡長版本字串（如 `31.1:MAGISK:R` → `31.1`），動態置中寬螢幕光暈，並支援進場掃描動畫與可尊重系統減少動態設定的呼吸光暈。
3. **驗證式 GitHub Releases 自動更新**：設定頁可開關每日最多一次的靜默檢查，或手動立即檢查；下載安裝一律須使用者確認，並強制驗證 HTTPS GitHub 網域、`SHA256SUMS.txt` 與官方正式簽章憑證指紋。
4. **診斷報告一鍵複製**：可展開診斷資訊並一鍵複製純文字報告（不含金鑰與隱私資訊），方便跨後端回報問題。
5. **精準主動後端偵測與真實模組/權限管理**：支援 Magisk 完整讀寫、KernelSU-Next `ksud profile get` 唯讀批次查詢、安全 `remove` 標記檔移除模組，以及 `ValidModuleId` / `ValidPackageName` / `ValidStagedZipPath` 白名單防護。

---

## 🔐 安全防護與架構設計

所有 `su` 指令皆集中於 [`RootShell.kt`](app/src/main/java/com/hankyleisplay/rootdeck/data/root/RootShell.kt)，採 **Sealed Interface 白名單設計**：

- **零任意字串執行**：不暴露任何 `exec(rawString)` API。
- **嚴格輸入驗證**：`ValidModuleId`、`ValidPackageName`、`ValidStagedZipPath`（含 ZIP 魔術位元組檢查）。
- **供應鏈更新防護**：[`UpdateParsers.kt`](app/src/main/java/com/hankyleisplay/rootdeck/data/update/UpdateParsers.kt) 與 [`AppUpdater.kt`](app/src/main/java/com/hankyleisplay/rootdeck/data/update/AppUpdater.kt) 強制驗證每層 HTTPS 重新導向網域、SHA-256 校驗檔、套件名稱、版本代碼與唯一正式簽章憑證指紋。
- **後端保護鎖**：後端判定為 `INDETERMINATE` 時，指令層同步封鎖 ZIP 安裝並停用授權修改。

```text
app/src/main/java/com/hankyleisplay/rootdeck/
├── AppContainer.kt                    # 手動 DI 容器（Real / Mock / NoRootPreview）
├── MainActivity.kt                    # Edge-to-Edge 啟動入口
├── domain/
│   ├── model/                         # RootStatus, RootDisplayFormatter, DiagnosticsReportFormatter, AppUpdate
│   └── repository/                    # RootSystem / Module / Superuser / Settings Repository 介面
├── data/
│   ├── root/                          # RootShell 白名單, RootBackendDetector, RootManagerLauncher, Real* Repo
│   ├── update/                        # UpdateParsers (純 Kotlin JSON/SemVer/SHA-256/憑證驗證), GitHubAppUpdater
│   ├── mock/                          # MockDataSource 與 Mock*Repository（展示模式）
│   └── preferences/                   # SharedPreferences / InMemory SettingsRepository
└── ui/
    ├── theme/                         # 主題色彩與 MotionPreferences (LocalReducedMotion)
    ├── i18n/                          # 繁體中文 / English 介面字串
    ├── state/                         # Dashboard / Modules / Superuser / Settings / Update ViewModel
    ├── components/                    # NoRootDegradationCard, ExpandableDiagnosticsSection, NoticeBanner, DeckCard
    ├── screens/                       # DashboardScreen, ModulesScreen, SuperuserScreen, SettingsScreen
    └── RootDeckApp.kt                 # 底部導覽列、ON_RESUME 重測、SAF ZIP 與更新對話框
```

---

## 🗺️ 開發路線圖

- [x] **v0.1.0**：Material 3 深藍 + 青色 UI 原型、Mock 資料分離、單元測試、Roborazzi 截圖
- [x] **v0.2.0**：真實 Root 偵測、`/data/adb/modules` 讀寫與 ZIP 安裝、Magisk `policies` DB、白名單 `RootShell`
- [x] **v0.2.1**：WSA-Next 實測修正（對稱式主動後端偵測、`ksud profile get` 官方介面、60s 主動授權流程、正式獨立 Keystore 簽章）
- [x] **v0.2.2**：一鍵開啟管理器授權＋返回自動重測、360° 滿圈與動態優化、SHA-256＋正式簽章驗證自動更新、診斷報告一鍵複製基礎
- [ ] **後續差異化優先序**：
  1. 跨後端統一儀表板（持續打磨）
  2. 模組清單／授權政策備份匯出與還原（換機、換後端一鍵恢復）
  3. 模組更新檢查（比對模組 `updateJson`）
  4. 診斷報告完整匯出與一鍵分享

---

## 🧪 建置、測試與發布規範

### 需求
- JDK 21
- Android SDK 35（Build-Tools 35.0.0）
- 目標裝置：Android 10+（API 29+）

### 常用指令

```bash
./gradlew :app:testDebugUnitTest --no-daemon
./gradlew :app:verifyRoborazziDebug --no-daemon
./gradlew :app:recordRoborazziDebug --no-daemon
./gradlew :app:assembleDebug :app:assembleRelease --no-daemon
```

### 發布規範

每次推送 `v*` 標籤觸發 GitHub Actions 發布前：
1. 必須提供完整的繁體中文 Release notes 檔案 `docs/releases/vX.Y.Z.md`，包含「新功能」、「修復」、「改進」、「下載與更新」、「已知問題」五個區段。
2. 正式標籤發布強制驗證 `ANDROID_KEYSTORE_BASE64`、`ANDROID_KEYSTORE_PASSWORD`、`ANDROID_KEY_ALIAS`、`ANDROID_KEY_PASSWORD` Secrets，且 `apksigner verify --verbose --print-certs` 不得出現 `CN=Android Debug`。

---

## 📄 授權

本專案採用 [GNU General Public License v3.0 (GPL-3.0)](LICENSE) 授權。
