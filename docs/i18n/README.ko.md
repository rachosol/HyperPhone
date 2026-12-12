<div align="center">

<img src="../../app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png" alt="HyperShield Logo" width="96">

# HyperShield

**Android 및 Xiaomi HyperOS용 초경량 발신자 식별 및 무음 스팸 필터 (`ROLE_CALL_SCREENING`)**

[English](../../README.md) | [Español](README.es.md) | [Português](README.pt.md) | [Français](README.fr.md) | [Deutsch](README.de.md) | [Italiano](README.it.md) | [简体中文](README.zh-CN.md) | [日本語](README.ja.md) | **한국어** | [Русский](README.ru.md)

</div>

---

## 개요

**HyperShield** (`com.rachosol.hypershield`)는 Android 또는 Xiaomi HyperOS 기본 전화 앱과 함께 조용히 동작하는 개인정보 보호 중심의 초경량 **발신자 식별 및 스팸 필터**입니다. 공식 `CallScreeningService` (`ROLE_CALL_SCREENING`)를 통해 벨이 울리기 전 밀리초 단위로 수신 전화를 평가합니다.

- **불필요한 기능 제거:** 별도 다이얼러, 연락처 관리자, 통화 녹음, 접근성 서비스가 전혀 없습니다.
- **100% 무료 오프라인 작동:** API 키 없이도 로컬 엔진이 블랙/화이트리스트, 읽기 전용 연락처 확인, 발신번호 표시제한, 국제전화 접두사, 사용자 지정 접두사 규칙, 방해 금지 시간, STIR/SHAKEN 스푸핑 및 CNAP 키워드를 판별합니다.
- **선택적 Gemini AI 지원:** 엄격한 1.5초 타임아웃과 즉각적인 로컬 폴백으로 통화 지연 없이 AI 위험 분석을 활성화할 수 있습니다.

---

## 스크린샷

| 필터링 및 그룹 기록 | 규칙 및 목록 | 설정 및 HyperOS 가이드 |
| :---: | :---: | :---: |
| ![필터링](../screenshots/01_filtering.png) | ![규칙 및 목록](../screenshots/02_rules.png) | ![설정](../screenshots/03_settings.png) |

---

## 주요 기능

- **필터링 탭:** 실시간 `ROLE_CALL_SCREENING` 상태와 통계, 번호별 그룹 기록(`MAX(timestamp) DESC`) 및 **SMS 경고** 필터, 수신 화면 위 실시간 플로팅 알림(Overlay), 내장 통화 시뮬레이터. 발신 통화(`DIRECTION_OUTGOING`)는 항상 제외됩니다.
- **규칙 및 목록 탭:** 블랙/화이트리스트, 스마트 차단(발신제한, 국제/원링 Wangiri, STIR/SHAKEN 실패, 의심 전화), **스미싱 방지 SMS 쉴드**(로컬 1차 필터 + 백그라운드 Gemini 분석), 방해 금지 시간, 사용자 지정 접두사 규칙.
- **설정 탭:** 원탭 `ROLE_CALL_SCREENING` 활성화, 선택적 무료 API 키(Gemini + IPQualityScore 30일 로컬 캐시), Xiaomi HyperOS 자동 시작·배터리·오버레이 바로가기.

---

## 🤖 선택적 월 $0 클라우드 확장 (무료 Gemini & IPQualityScore 키 + 30일 캐시)

기본적으로 **HyperShield**는 로컬 지능형 규칙 엔진(접두사, 블랙/화이트리스트, Wangiri, STIR/SHAKEN, 통신사 CNAP 라벨)을 통해 **100% 오프라인 및 무료**로 작동합니다.

**설정**에서 신용카드 없이 100% 무료인 개인 API 키 2종을 선택적으로 추가할 수 있으며, 모두 **기기 내부에만 로컬로 저장**됩니다:

1. **무료 Gemini API 키 (`gemini-3.5-flash-lite`) — 통화 분석 및 스미싱 방지 SMS 쉴드:** [Google AI Studio](https://aistudio.google.com/app/apikey)에서 **"Create API key"**를 생성하고 **설정 → Gemini API 키**에 붙여넣습니다. 결제(*Set up billing*)를 켜지 않는 한 신용카드 없이 100% 무료입니다.
2. **무료 IPQualityScore API 키 (월 1,000회 무료) + 30일 로컬 Room 캐시:** [IPQualityScore](https://www.ipqualityscore.com/create-account)에서 신용카드 없이 무료 계정을 만들고 *Phone Number Validation API* 키를 **설정 → IPQualityScore API 키**에 붙여넣습니다. 연락처·목록·CNAP·Wangiri 및 **30일 이내 캐시된 번호**는 **API 호출 0회**로 즉시 판정하며, 미캐시 번호만 조회(실제 통화 **2.5초** / 시뮬레이터 **5초** 타임아웃) 후 30일간 캐시합니다.
   - **중요 안내 (개인 이메일 가입 시):** Gmail 등 개인 이메일로 가입해 초기 크레딧이 `0`이거나 키 테스트 시 `"insufficient credits"`가 표시되면 `support@ipqualityscore.com`(또는 포털의 **Contact Us**)으로 무료 플랜의 월 **1,000 크레딧** 활성화를 요청하세요.

---

## 최소한의 투명한 권한

| 권한 | 목적 | 필수 여부 |
| :--- | :--- | :---: |
| `BIND_SCREENING_SERVICE` (`ROLE_CALL_SCREENING`) | Android가 수신 전화 무음 심사를 HyperShield에 위임하도록 허용합니다. | 필수 |
| `READ_CONTACTS` | 저장된 연락처를 안전한 번호로 인식하기 위한 **읽기 전용** 조회(`ContactsContract.PhoneLookup`). 수정하거나 외부로 전송하지 않습니다. | 권장 |
| `POST_NOTIFICATIONS` | 의심 전화나 스미싱 SMS가 감지되면 알림을 표시합니다. | 선택 |
| `SYSTEM_ALERT_WINDOW` | 수신 화면(잠금 화면 포함) 위에 실시간 플로팅 경고 배너를 표시합니다. | 선택 |
| `RECEIVE_SMS` | 규칙에서 **스미싱 방지 SMS 쉴드**를 켤 때만 요청됩니다. 과거 SMS는 읽지 않습니다(`READ_SMS` 미사용). | 선택 |
| `INTERNET` | 선택적 Gemini 또는 IPQualityScore 키를 설정한 경우에만 사용됩니다. | 선택 |

> **요청하지 않는 권한:** `CALL_PHONE`, `WRITE_CONTACTS`, `RECORD_AUDIO`, `READ_CALL_LOG`, `READ_SMS` 및 접근성 서비스를 요청하지 않습니다.

---

## 아키텍처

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

## 빌드 및 테스트

```bash
git clone https://github.com/rachosol/HyperShield.git
cd HyperShield
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

---

## 작성자

개발자: **Ramiro Choperena**
저장소: [https://github.com/rachosol/HyperShield](https://github.com/rachosol/HyperShield)
