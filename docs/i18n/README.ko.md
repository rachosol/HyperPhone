<div align="center">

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

- **필터링 탭:** 실시간 `ROLE_CALL_SCREENING` 상태와 통계, 번호별 그룹 기록(`MAX(timestamp) DESC`) 및 시간순 상세 타임라인, 내장 통화 시뮬레이터. 발신 통화(`DIRECTION_OUTGOING`)는 항상 제외됩니다.
- **규칙 및 목록 탭:** 블랙리스트/화이트리스트, 스마트 차단(발신제한, 국제전화, 미등록 번호, STIR/SHAKEN 실패), 방해 금지 시간, 사용자 지정 접두사 규칙.
- **설정 탭:** 원탭 `ROLE_CALL_SCREENING` 활성화, 오프라인 / Gemini AI 전환, Xiaomi HyperOS 자동 시작 및 배터리 절약 예외 바로가기.

---

## 🤖 선택적 AI 분석 (무료 Gemini API 키)

기본적으로 **HyperShield**는 로컬 지능형 규칙 엔진(접두사, 블랙/화이트리스트, STIR/SHAKEN, 상업용 키워드)을 통해 **100% 오프라인 및 무료**로 작동합니다.

선택적으로 개인 무료 키를 사용해 문맥 기반 스팸 분석을 강화하려면 다음 3단계를 따르세요:

1. [Google AI Studio](https://aistudio.google.com/app/apikey)를 열고 Google 계정으로 로그인합니다.
2. **"Create API key"** 버튼을 눌러 새 프로젝트 또는 기존 프로젝트에 키를 생성합니다.
3. 생성된 키(`AIzaSy...`)를 복사해 HyperShield의 **설정 → Gemini API 키**에 붙여넣습니다.

> **100% 무료 및 로컬 저장:** 결제(*Set up billing*)를 활성화하지 않는 한 신용카드 없이 무료로 사용할 수 있습니다. 입력한 키는 **기기 내부에만 로컬로 저장**됩니다.

---

## 최소한의 투명한 권한

| 권한 | 목적 | 필수 여부 |
| :--- | :--- | :---: |
| `BIND_SCREENING_SERVICE` (`ROLE_CALL_SCREENING`) | Android가 수신 전화 무음 심사를 HyperShield에 위임하도록 허용합니다. | 필수 |
| `READ_CONTACTS` | 저장된 연락처를 안전한 번호로 인식하기 위한 **읽기 전용** 조회(`ContactsContract.PhoneLookup`). 수정하거나 외부로 전송하지 않습니다. | 권장 |
| `POST_NOTIFICATIONS` | 의심스럽거나 차단된 통화가 감지되면 간단한 알림을 표시합니다. | 선택 |
| `INTERNET` | 선택적 Gemini AI 분석을 활성화한 경우에만 사용됩니다. | 선택 |

> **요청하지 않는 권한:** `CALL_PHONE`, `WRITE_CONTACTS`, `RECORD_AUDIO`, `READ_CALL_LOG` 및 접근성 서비스를 요청하지 않습니다.

---

## 아키텍처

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
