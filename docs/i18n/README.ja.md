<div align="center">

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

- **フィルタリングタブ：** `ROLE_CALL_SCREENING` の稼働状況とリアルタイム統計、番号別に集約された履歴（`MAX(timestamp) DESC` 順）と時系列タイムライン、アプリ内着信シミュレーター。発信通話 (`DIRECTION_OUTGOING`) は常に除外されます。
- **ルール＆リストタブ：** ブラックリスト/ホワイトリスト、スマートブロック（非通知・国際・未登録・STIR/SHAKEN 失敗）、サイレント時間帯、カスタムプレフィックスルール。
- **設定タブ：** `ROLE_CALL_SCREENING` のワンタップ有効化、オフライン/Gemini AI 切替、Xiaomi HyperOS の自動起動・バッテリー最適化ショートカット。

---

## 🤖 オプションの AI 分析（無料 Gemini API キー）

デフォルトでは、**HyperShield** はローカルのインテリジェントルールエンジン（プレフィックス、ブラック/ホワイトリスト、STIR/SHAKEN、商用キーワード）により **100% オフライン・無料**で動作します。

必要に応じてご自身の無料 API キーで文脈判定を強化するには、次の 3 ステップで設定できます：

1. [Google AI Studio](https://aistudio.google.com/app/apikey) を開き、Google アカウントでログインします。
2. **「Create API key」** をクリックし、新規または既存のプロジェクトでキーを作成します。
3. 生成されたキー（`AIzaSy...`）をコピーし、HyperShield 内の **設定 → Gemini API キー** に貼り付けます。

> **100% 無料＆プライバシー重視：** 請求設定（*Set up billing*）を有効にしない限り、クレジットカード不要・無料で利用できます。キーは**端末内にのみローカル保存**されます。

---

## 最小限かつ透明な権限

| 権限 | 用途 | 必須 |
| :--- | :--- | :---: |
| `BIND_SCREENING_SERVICE` (`ROLE_CALL_SCREENING`) | 着信のサイレント審査を HyperShield に委譲するために使用します。 | はい |
| `READ_CONTACTS` | 保存済み連絡先を安全と認識するための**読み取り専用**照合 (`ContactsContract.PhoneLookup`)。変更や外部送信は一切行いません。 | 推奨 |
| `POST_NOTIFICATIONS` | 不審またはブロックされた着信を控えめに通知します。 | 任意 |
| `INTERNET` | オプションの Gemini AI 判定を有効にした場合のみ使用します。 | 任意 |

> **要求しない権限：** `CALL_PHONE`、`WRITE_CONTACTS`、`RECORD_AUDIO`、`READ_CALL_LOG`、ユーザー補助サービスは一切要求しません。

---

## アーキテクチャ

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
