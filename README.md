<div align="center">

# RootDeck

**現代化的 Android Root 管理器前端 · Material 3 深藍 + 青色設計**  
*A local-first, privacy-respecting, open-source Android Root manager UI built with Kotlin & Jetpack Compose.*

[![Latest Release](https://img.shields.io/github/v/release/hankyleisplay/RootDeck?color=22d3ee&label=Release)](https://github.com/hankyleisplay/RootDeck/releases/latest)
[![CI](https://github.com/hankyleisplay/RootDeck/actions/workflows/ci.yml/badge.svg)](https://github.com/hankyleisplay/RootDeck/actions/workflows/ci.yml)
[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-047857.svg)](LICENSE)
![Platform](https://img.shields.io/badge/Android-10%2B%20(API%2029%2B)-0d1526)
![Stack](https://img.shields.io/badge/Kotlin-Jetpack%20Compose%20M3-22d3ee)

[下載最新版本](https://github.com/hankyleisplay/RootDeck/releases/latest) · [設計概念圖](#-設計概念圖) · [功能截圖](#-功能截圖) · [架構設計](#-架構與資料分離) · [開發路線圖](#-開發路線圖)

</div>

---

## 💡 核心原則

與 **Aether 系列**專案一致：

- **本機優先（Local-First）**：所有狀態與偏好設定皆於裝置本機處理與儲存。
- **隱私至上（Privacy）**：v0.1.0 **零權限宣告**（無 `INTERNET` 權限），無廣告、無遙測、無追蹤。
- **開源自由（Open Source）**：採用 GNU GPL v3.0 授權。
- **繁體中文優先**：預設繁體中文（台灣）介面，支援即時切換 English。
- **深色優先設計**：Material 3 深藍（`#080E1A`）+ 青色（`#22D3EE`）視覺語言，同時完整支援淺色與跟隨系統主題。

---

## 🎨 設計概念圖

> 註：目前 `docs/design/concept.png` 為依 Material 3 深藍 + 青色規格繪製的概念示意圖，可隨時替換為您的原始設計稿。

<p align="center">
  <img src="docs/design/concept.png" alt="RootDeck Material 3 Design Concept" width="100%" />
</p>

---

## 📸 功能截圖（v0.1.0 UI 原型）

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
      <strong>模組管理</strong><br /><br />
      <img src="docs/screenshots/modules-dark.png" alt="Modules Screen" />
    </td>
  </tr>
  <tr>
    <td align="center" width="33%">
      <strong>超級使用者權限</strong><br /><br />
      <img src="docs/screenshots/superuser-dark.png" alt="Superuser Screen" />
    </td>
    <td align="center" width="33%">
      <strong>設定頁</strong><br /><br />
      <img src="docs/screenshots/settings-dark.png" alt="Settings Screen" />
    </td>
    <td align="center" width="33%">
      <strong>設計重點</strong><br /><br />
      <sub>
        • Canvas 青色漸層狀態環（Root Active）<br />
        • 裝置資訊與系統完整性徽章<br />
        • 即時搜尋、篩選與重啟生效標記<br />
        • 允許／拒絕分段切換與復原提示<br />
        • 深色／淺色／系統與雙語即時切換
      </sub>
    </td>
  </tr>
</table>

---

## ✨ v0.1.0 功能總覽（Mock UI 原型）

v0.1.0 為純 UI 原型階段，使用獨立的 Mock 資料層，不執行任何真實 Root 指令，可安全安裝於**任何 Android 10+ 手機或模擬器**上展示與體驗：

1. **首頁儀表板**：`Root Active` 狀態環（`Canvas` 青色漸層光暈與刻度環）、核心指標（已啟用模組數、已授權應用數、Zygisk 狀態）、快速操作（重新啟動／軟重啟／Recovery／Bootloader，含確認對話框）、裝置資訊卡（型號、Android 版本、核心版本、安全修補）與系統完整性卡（`BASIC` / `DEVICE` / `STRONG` 與狀態徽章）。
2. **模組管理**：模組卡片列表（圖示、名稱、版本、作者、說明、標籤、檔案大小）、即時搜尋、篩選標籤（全部／已啟用／已停用）、開關切換（含「重啟後生效」標記）與詳情 Bottom Sheet。
3. **超級使用者**：權限列表（App 圖示、名稱、套件名、UID、呼叫次數）、允許／拒絕分段控制（`SingleChoiceSegmentedButtonRow`）、即時搜尋、權限開關切換與「復原」Snackbar。
4. **設定頁**：主題切換（深色／淺色／跟隨系統）、介面語言（繁體中文／English）、隱私原則說明、v0.2.0 路線圖與關於資訊（GPL-3.0 摘要對話框）。
5. **底部導覽列**：首頁 / 模組 / 權限 / 設定。

---

## 🏗️ 架構與資料分離

UI 與 ViewModel 僅透過 `domain/repository` 介面存取資料，v0.2.0 接上真實 Root 後端時僅需替換 [`AppContainer.kt`](app/src/main/java/com/hankyleisplay/rootdeck/AppContainer.kt) 中的實作，無須重寫任何畫面：

```text
app/src/main/java/com/hankyleisplay/rootdeck/
├── AppContainer.kt                    # 手動 DI 容器（Mock / 未來 Real 後端切換點）
├── MainActivity.kt                    # Edge-to-Edge 啟動入口
├── domain/
│   ├── model/                         # RootStatus, DeviceInfo, RootModule, SuperuserApp, AppSettings
│   └── repository/                    # RootSystemRepository, ModuleRepository, SuperuserRepository, SettingsRepository
├── data/
│   ├── mock/                          # v0.1.0 MockDataSource 與 Mock*Repository
│   └── preferences/                   # InMemory / SharedPreferencesSettingsRepository
└── ui/
    ├── theme/                         # Deep Navy + Cyan 深色 / Arctic Blue 淺色 Material 3 主題
    ├── i18n/                          # 繁體中文 / English 介面字串
    ├── state/                         # Dashboard / Modules / Superuser / Settings ViewModel
    ├── components/                    # DeckCard, StatusPill, MockModeBanner, DeckSearchField
    ├── screens/                       # DashboardScreen, ModulesScreen, SuperuserScreen, SettingsScreen
    └── RootDeckApp.kt                 # 底部導覽列與全域 Snackbar 外殼
```

---

## 🗺️ 開發路線圖

- [x] **v0.1.0**：Material 3 深藍 + 青色 UI 原型、Mock 資料分離、單元測試、Roborazzi 截圖、GitHub Release APK
- [ ] **v0.2.0**：
  - 偵測真實 Root 狀態（`su` 執行、Magisk / KernelSU 版本偵測）
  - 讀取 `/data/adb/modules` 模組清單與 `module.prop`，透過 `disable` 檔案啟用／停用模組
  - 超級使用者權限讀取（Magisk 資料庫 / KernelSU 介面）
  - 模組 ZIP 安裝與驗證流程

---

## 🧪 建置、測試與發布規範

### 需求
- JDK 21
- Android SDK 35（Build-Tools 35.0.0）
- 目標裝置：Android 10+（API 29+）

### 常用指令

```bash
# 執行單元測試（含資料層與 ViewModel 測試）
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
