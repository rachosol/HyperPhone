<div align="center">

<img src="../../app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png" alt="HyperShield Logo" width="96">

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

- **过滤主页：** 实时展示 `ROLE_CALL_SCREENING` 状态与计数；按号码分组的历史记录（`MAX(timestamp) DESC`），支持 **短信预警** 筛选、来电实时悬浮预警条（Overlay）与内置来电模拟器。去电 (`DIRECTION_OUTGOING`) 始终跳过。
- **规则与列表：** 黑白名单、智能拦截（隐藏号码、国际/Wangiri 字冠、STIR/SHAKEN 校验失败、可选拦截可疑来电）、**防钓鱼短信护盾 (Anti-Smishing)**（本地零消耗预筛 + 后台 Gemini 研判）、静音时段与自定义前缀规则。
- **设置与 HyperOS 优化：** 一键申请 `ROLE_CALL_SCREENING` 角色、可选免费密钥（Gemini + IPQualityScore 与 30 天本地缓存）及小米 HyperOS 自启动、省电策略和悬浮窗快捷入口。

---

## 🤖 可选 $0/月云端增强（免费 Gemini & IPQualityScore 密钥 + 30 天本地缓存）

默认情况下，**HyperShield** 通过本地智能规则引擎 **100% 离线且免费**运行（自定义前缀、黑白名单、Wangiri 字冠、STIR/SHAKEN 与运营商 CNAP 标签）。

您可在 **设置** 中按需配置两把 **100% 免费（无需信用卡）**的个人 API 密钥——均**仅保存在本机**：

1. **免费 Gemini API 密钥 (`gemini-3.5-flash-lite`) — 来电分析与防钓鱼短信护盾：** 打开 [Google AI Studio](https://aistudio.google.com/app/apikey)，点击 **「Create API key」** 并将密钥（`AIzaSy...`）粘贴到 **设置 → Gemini API 密钥**。不开启结算（*Set up billing*）即完全免费、免信用卡。
2. **免费 IPQualityScore API 密钥（每月 1,000 次免费）+ 30 天本地 Room 缓存：** 前往 [IPQualityScore](https://www.ipqualityscore.com/create-account) 免费注册（免信用卡），复制 *Phone Number Validation API* 密钥并粘贴到 **设置 → IPQualityScore API 密钥**。联系人、黑白名单、CNAP 标签、Wangiri 前缀及 **30 天内已缓存号码** 均消耗 **0 次 API**；仅未知未缓存号码会发起查询（实时来电 **2.5 秒**超时 / 模拟器 **5 秒**超时）并缓存结果 30 天。
   - **重要提示（个人邮箱注册）：** 如果您使用个人邮箱（如 Gmail）注册后初始额度为 `0` 或测试密钥时提示 `"insufficient credits"`，请发送邮件至 `support@ipqualityscore.com`（或通过官网 **Contact Us**）申请激活免费计划的每月 **1,000 额度**。

---

## 最小化透明权限说明

| 权限 | 用途 | 是否必需 |
| :--- | :--- | :---: |
| `BIND_SCREENING_SERVICE` (`ROLE_CALL_SCREENING`) | 允许 Android 将来电静默评估委托给 HyperShield。 | 必需 |
| `READ_CONTACTS` | 严格**只读**查询 (`ContactsContract.PhoneLookup`)，用于识别已保存联系人并放行，绝不写入或导出。 | 推荐 |
| `POST_NOTIFICATIONS` | 在拦截可疑来电或检测到钓鱼短信时显示通知。 | 可选 |
| `SYSTEM_ALERT_WINDOW` | 在来电界面（含锁屏）顶部显示实时悬浮风险提示。 | 可选 |
| `RECEIVE_SMS` | 仅当您在「规则」中主动开启 **防钓鱼短信护盾** 时申请。不读取历史短信（未声明 `READ_SMS`）。 | 可选 |
| `INTERNET` | 仅在配置可选 Gemini 或 IPQualityScore 密钥时使用，离线模式下零网络访问。 | 可选 |

> **绝不申请：** 不申请 `CALL_PHONE`、`WRITE_CONTACTS`、`RECORD_AUDIO`、`READ_CALL_LOG`、`READ_SMS` 或无障碍权限。

---

## 架构目录

```text
app/src/main/java/com/rachosol/hypershield/
├── HyperShieldApp.kt
├── MainActivity.kt
├── ai/ (GeminiCallRiskClassifier, SmsSmishingAnalyzer)
├── data/ (Room DB v2 + PhoneReputationCache, IpQualityScoreClient, DataStore, repository)
├── service/ (HyperCallScreeningService, CallerAlertOverlayService, SmsSmishingReceiver)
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
