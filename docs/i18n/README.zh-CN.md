<div align="center">

# HyperShield

**适用于 Android 与小米澎湃 OS (HyperOS) 的超轻量来电识别与静默防骚扰拦截器 (`ROLE_CALL_SCREENING`)**

[English](../../README.md) | [Español](README.es.md) | [Português](README.pt.md) | [Français](README.fr.md) | [Deutsch](README.de.md) | [Italiano](README.it.md) | **简体中文** | [日本語](README.ja.md) | [한국어](README.ko.md) | [Русский](README.ru.md)

</div>

---

## 简介

**HyperShield** (`com.rachosol.hypershield`) 是一款注重隐私的超轻量**来电识别与静默垃圾电话过滤应用**，作为 Android / 小米 HyperOS 原生拨号器的静默辅助运行。应用依托官方 `CallScreeningService` (`ROLE_CALL_SCREENING`)，在手机响铃前的毫秒级时间内完成来电评估。

- **零冗余功能：** 不替换系统拨号器、不含联系人管理、不含通话录音、不使用无障碍服务。
- **完全免费且支持纯离线：** 本地启发式引擎自动评估黑白名单、只读联系人校验、隐藏/私密号码、国际字冠、自定义前缀规则、静音时段、STIR/SHAKEN 伪造检测及 CNAP 商业关键词，无需任何 API 密钥。
- **可选 Gemini AI 增强：** 支持开启可选 AI 风险分析（严格 1.5 秒超时并即时回退至本地规则引擎，绝不延迟接听）。

---

## 应用截图

| 拦截记录与分组统计 | 规则与黑白名单 | 设置与 HyperOS 指南 |
| :---: | :---: | :---: |
| ![拦截记录](../screenshots/01_filtering.png) | ![规则与列表](../screenshots/02_rules.png) | ![设置](../screenshots/03_settings.png) |

---

## 核心特性

- **过滤主页：** 实时展示 `ROLE_CALL_SCREENING` 防护状态与拦截/可疑/放行计数；按号码分组的历史记录（按 `MAX(timestamp) DESC` 排序）及完整时间轴；内置来电模拟器。去电 (`DIRECTION_OUTGOING`) 始终跳过检测。
- **规则与列表：** 黑名单/白名单一键管理、智能拦截开关（隐藏号码、国际来电、陌生来电、STIR/SHAKEN 校验失败）、静音时段与自定义前缀规则。
- **设置与 HyperOS 优化：** 一键申请 `ROLE_CALL_SCREENING` 角色、纯离线 / Gemini AI 切换、小米 HyperOS 自启动与省电策略快捷入口。

---

## 🤖 可选 AI 智能分析（免费 Gemini API 密钥）

默认情况下，**HyperShield** 通过本地智能规则引擎 **100% 离线且免费**运行（支持自定义前缀、黑白名单、STIR/SHAKEN 校验与商业关键词识别）。

如需可选启用 Gemini AI 上下文分析，仅需 3 步即可配置您自己的免费密钥：

1. 打开 [Google AI Studio](https://aistudio.google.com/app/apikey) 并使用您的 Google 账号登录。
2. 点击 **「Create API key」** 按钮，在新项目或现有项目中生成密钥。
3. 复制生成的密钥（`AIzaSy...`），粘贴到 HyperShield 的 **设置 → Gemini API 密钥** 中。

> **100% 免费且隐私安全：** 只要不开启结算（*Set up billing*），即可零费用、免信用卡在免费额度内使用。您的 API 密钥**仅保存在设备本地**，绝不上传或共享。

---

## 最小化透明权限说明

| 权限 | 用途 | 是否必需 |
| :--- | :--- | :---: |
| `BIND_SCREENING_SERVICE` (`ROLE_CALL_SCREENING`) | 允许 Android 将来电静默评估委托给 HyperShield。 | 必需 |
| `READ_CONTACTS` | 严格**只读**查询 (`ContactsContract.PhoneLookup`)，用于识别已保存联系人并放行，绝不写入或导出。 | 推荐 |
| `POST_NOTIFICATIONS` | 在拦截或发现可疑来电时显示轻量化通知。 | 可选 |
| `INTERNET` | 仅在主动开启可选 Gemini AI 识别时使用，离线模式下零网络访问。 | 可选 |

> **绝不申请：** 不申请 `CALL_PHONE`、`WRITE_CONTACTS`、`RECORD_AUDIO`、`READ_CALL_LOG` 或无障碍权限。

---

## 架构目录

```text
app/src/main/java/com/rachosol/hypershield/
├── HyperShieldApp.kt
├── MainActivity.kt
├── ai/ (AppCheckConfig, GeminiCallRiskClassifier)
├── data/ (Room DB, DataStore preferences, repository)
├── service/ (HyperCallScreeningService)
└── ui/ (HyperShieldViewModel, components, screens, theme)
```

---

## 构建与测试

```bash
git clone https://github.com/rachosol/HyperShield.git
cd HyperShield
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

---

## 作者

开发者：**Ramiro Choperena**
仓库地址：[https://github.com/rachosol/HyperShield](https://github.com/rachosol/HyperShield)
