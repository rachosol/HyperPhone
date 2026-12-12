<div align="center">

<img src="../../app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png" alt="HyperShield Logo" width="96">

# HyperShield

**Android・Xiaomi HyperOS 向け超軽量 発信者番号通知＆サイレント迷惑電話フィルター (`ROLE_CALL_SCREENING`)**

[English](../../README.md) | [Español](README.es.md) | [Português](README.pt.md) | [Français](README.fr.md) | [Deutsch](README.de.md) | [Italiano](README.it.md) | [简体中文](README.zh-CN.md) | **日本語** | [한국어](README.ko.md) | [Русский](README.ru.md)

</div>

---

## 概要

**HyperShield** (`com.rachosol.hypershield`) は、Android や Xiaomi HyperOS の標準電話アプリと静かに連携するプライバシー重視の超軽量 **発信者番号通知・迷惑電話フィルター** です。Android 公式の `CallScreeningService` (`ROLE_CALL_SCREENING`) を使用し、着信音が鳴る前の数ミリ秒で着信を判定します。

- **不要な機能を完全排除：** 独自ダイヤラー、連絡先管理、通話録音、ユーザー補助サービスは一切含みません。
- **完全無料・オフライン動作：** API キー不要のローカルエンジンがブラック/ホワイトリスト、読み取り専用の連絡先照合、非通知番号、国際番号、カスタムプレフィックス、サイレント時間帯、STIR/SHAKEN なりすまし検証、CNAP キーワードを判定します。
- **オプションの Gemini AI 強化：** 厳格な 1.5 秒タイムアウトと即時ローカルフォールバックを備えた AI リスク判定を任意で有効化できます。

---

## スクリーンショット

| フィルタリング＆グループ履歴 | ルール＆リスト | 設定＆HyperOS ガイド |
| :---: | :---: | :---: |
| ![フィルタリング](../screenshots/01_filtering.png) | ![ルールとリスト](../screenshots/02_rules.png) | ![設定](../screenshots/03_settings.png) |

---

## 主な機能

- **フィルタリングタブ：** `ROLE_CALL_SCREENING` 稼働状況と統計、番号別集約履歴（`MAX(timestamp) DESC`）と **SMS警告** フィルター、着信画面上のリアルタイム警告オーバーレイ、内蔵シミュレーター。発信通話 (`DIRECTION_OUTGOING`) は常に除外されます。
- **ルール＆リストタブ：** ブラック/ホワイトリスト、スマートブロック（非通知・国際/ワンギリ・STIR/SHAKEN 失敗・不審着信）、**スミッシング対策 SMSシールド**（ローカル事前フィルタ＋バックグラウンド Gemini 解析）、サイレント時間帯、カスタムプレフィックス。
- **設定タブ：** `ROLE_CALL_SCREENING` のワンタップ有効化、任意の無料 API キー（Gemini＋IPQualityScore 30日ローカルキャッシュ）、Xiaomi HyperOS の自動起動・バッテリー・オーバーレイ設定ショートカット。

---

## 🤖 任意の無料強化（Gemini & IPQualityScore 無料キー + 30日ローカルキャッシュ）

デフォルトでは、**HyperShield** はローカルルールエンジン（プレフィックス、ブラック/ホワイトリスト、ワンギリ、STIR/SHAKEN、キャリア CNAP ラベル）により **100% オフライン・無料**で動作します。

**設定** でクレジットカード不要・無料の個人 API キーを2種類まで任意登録できます（いずれも**端末内のみにローカル保存**）：

1. **無料 Gemini API キー (`gemini-3.5-flash-lite`) — 着信分析＆スミッシング対策 SMS：** [Google AI Studio](https://aistudio.google.com/app/apikey) で **「Create API key」** を作成し、**設定 → Gemini API キー** に貼り付けます。請求設定（*Set up billing*）を有効にしない限りクレジットカード不要・完全無料です。
2. **無料 IPQualityScore API キー（月 1,000 回無料）+ 30日ローカルキャッシュ：** [IPQualityScore](https://www.ipqualityscore.com/create-account) でクレジットカード不要の無料アカウントを作成し、*Phone Number Validation API* キーを **設定 → IPQualityScore API キー** に貼り付けます。連絡先・リスト・CNAP・ワンギリ・**30日以内のキャッシュ済み番号**は **API 消費 0 回** で即判定され、未キャッシュの不明番号のみ照会（実着信 **2.5 秒** / シミュレーター **5 秒** タイムアウト）して 30 日間キャッシュします。
   - **重要な注意（個人メールで登録した場合）：** Gmail などの個人メールアドレスで登録して初期クレジットが `0` になっていたり、キーテスト時に `"insufficient credits"` と表示される場合は、`support@ipqualityscore.com`（またはポータルの **Contact Us**）へ無料プランの月間 **1,000 クレジット** 有効化を依頼してください。

---

## 最小限かつ透明な権限

| 権限 | 用途 | 必須 |
| :--- | :--- | :---: |
| `BIND_SCREENING_SERVICE` (`ROLE_CALL_SCREENING`) | 着信のサイレント審査を HyperShield に委譲するために使用します。 | はい |
| `READ_CONTACTS` | 保存済み連絡先を安全と認識するための**読み取り専用**照合 (`ContactsContract.PhoneLookup`)。変更や外部送信は一切行いません。 | 推奨 |
| `POST_NOTIFICATIONS` | 不審着信や詐欺 SMS（スミッシング）の検出時に通知します。 | 任意 |
| `SYSTEM_ALERT_WINDOW` | 着信画面（ロック画面含む）の上にライブ警告ピルを表示します。 | 任意 |
| `RECEIVE_SMS` | ルールで **スミッシング対策 SMSシールド** を有効にした場合のみ要求されます。過去 SMS は一切読み取りません（`READ_SMS` 不使用）。 | 任意 |
| `INTERNET` | 任意の Gemini または IPQualityScore キーを設定した場合のみ使用します。 | 任意 |

> **要求しない権限：** `CALL_PHONE`、`WRITE_CONTACTS`、`RECORD_AUDIO`、`READ_CALL_LOG`、`READ_SMS`、ユーザー補助サービスは一切要求しません。

---

## アーキテクチャ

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

## ビルドとテスト

```bash
git clone https://github.com/rachosol/HyperShield.git
cd HyperShield
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

---

## 作者

開発者：**Ramiro Choperena**
リポジトリ：[https://github.com/rachosol/HyperShield](https://github.com/rachosol/HyperShield)
