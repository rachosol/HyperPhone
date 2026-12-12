<div align="center">

<img src="../../app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png" alt="HyperShield Logo" width="96">

# HyperShield

**Ультралёгкий определитель номера и тихий спам-фильтр (`ROLE_CALL_SCREENING`) для Android и Xiaomi HyperOS**

[English](../../README.md) | [Español](README.es.md) | [Português](README.pt.md) | [Français](README.fr.md) | [Deutsch](README.de.md) | [Italiano](README.it.md) | [简体中文](README.zh-CN.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | **Русский**

</div>

---

## Обзор

**HyperShield** (`com.rachosol.hypershield`) — это приватный ультралёгкий **определитель номера и тихий фильтр спама**, который незаметно дополняет встроенную звонилку Android или Xiaomi HyperOS. Используя официальный сервис `CallScreeningService` (`ROLE_CALL_SCREENING`), HyperShield проверяет входящие вызовы за миллисекунды ещё до начала звонка.

- **Ничего лишнего:** без замены звонилки, без менеджера контактов, без записи разговоров и без служб специальных возможностей.
- **100% бесплатно и офлайн:** локальный эвристический движок проверяет чёрный/белый списки, контакты в режиме «только чтение», скрытые номера, международные префиксы, пользовательские правила, Тихие часы, STIR/SHAKEN и ключевые слова CNAP без API-ключа.
- **Опциональный Gemini ИИ:** оценка риска со строгим таймаутом 1,5 с и мгновенным переключением на локальный движок.

---

## Скриншоты

| Фильтрация и сгруппированная история | Правила и списки | Настройки и гайд HyperOS |
| :---: | :---: | :---: |
| ![Фильтрация](../screenshots/01_filtering.png) | ![Правила и списки](../screenshots/02_rules.png) | ![Настройки](../screenshots/03_settings.png) |

---

## Основные возможности

- **Вкладка «Фильтрация»:** статус роли `ROLE_CALL_SCREENING`, счётчики, сгруппированная история (`MAX(timestamp) DESC`) с фильтром **SMS-угрозы**, плавающее предупреждение поверх звонка (Overlay) и встроенный симулятор. Исходящие вызовы (`DIRECTION_OUTGOING`) всегда игнорируются.
- **Вкладка «Правила и списки»:** чёрный/белый списки, умная блокировка (скрытые, международные/Wangiri, STIR/SHAKEN, подозрительные вызовы), **Щит Анти-Смишинг (SMS)** (локальный пре-фильтр + фоновый анализ Gemini), Тихие часы и правила по префиксам.
- **Вкладка «Настройки»:** активация `ROLE_CALL_SCREENING` в одно нажатие, опциональные бесплатные ключи (Gemini + IPQualityScore с 30-дневным локальным кэшем) и переходы к автозапуску, батарее и наложению в Xiaomi HyperOS.

---

## 🤖 Опциональные модули за $0/мес (Бесплатные ключи Gemini и IPQualityScore + Кэш 30 дней)

По умолчанию **HyperShield** работает **100% офлайн и бесплатно** на базе локального движка умных правил (префиксы, чёрный/белый списки, Wangiri, STIR/SHAKEN и сетевые метки оператора CNAP).

В **Настройках** можно дополнительно указать два **100% бесплатных (без банковской карты)** личных API-ключа — оба хранятся **исключительно локально на вашем телефоне**:

1. **Бесплатный API-ключ Gemini (`gemini-3.5-flash-lite`) — звонки и щит Анти-Смишинг SMS:** Откройте [Google AI Studio](https://aistudio.google.com/app/apikey), нажмите **«Create API key»** и вставьте ключ (`AIzaSy...`) в **Настройки → API-ключ Gemini**. Пока вы не включите оплату (*Set up billing*), сервис полностью бесплатен без привязки карты.
2. **Бесплатный API-ключ IPQualityScore (1 000 проверок/мес) + локальный кэш на 30 дней:** Создайте бесплатный аккаунт без карты на [IPQualityScore](https://www.ipqualityscore.com/create-account), скопируйте ключ (*Phone Number Validation API*) и вставьте его в **Настройки → IPQualityScore API-ключ**. Контакты, списки, метки CNAP, префиксы Wangiri и номера в кэше (< **30 дней**) тратят **0 запросов API**; только неизвестные номера проверяются (таймаут **2,5 с** при реальном звонке / **5 с** в симуляторе) и кэшируются на 30 дней.
   - **Важное примечание (личные почтовые ящики):** Если вы регистрируетесь с личной почтой (например, Gmail) и баланс начинается с `0` кредитов или при проверке ключа появляется `"insufficient credits"`, напишите на `support@ipqualityscore.com` (или через **Contact Us** на портале) с просьбой активировать **1 000 бесплатных кредитов в месяц**.

---

## Минимальные и прозрачные разрешения

| Разрешение | Назначение | Обязательно? |
| :--- | :--- | :---: |
| `BIND_SCREENING_SERVICE` (`ROLE_CALL_SCREENING`) | Позволяет Android делегировать тихую проверку входящих вызовов HyperShield. | Да |
| `READ_CONTACTS` | Строго **только чтение** (`ContactsContract.PhoneLookup`) для распознавания сохранённых контактов как безопасных. | Рекомендуется |
| `POST_NOTIFICATIONS` | Показывает уведомления о подозрительных звонках и мошеннических SMS (смишинге). | Опционально |
| `SYSTEM_ALERT_WINDOW` | Показывает плавающую карточку предупреждения поверх входящего вызова (включая экран блокировки). | Опционально |
| `RECEIVE_SMS` | Запрашивается только при включении **Щита Анти-Смишинг (SMS)** в Правилах. Не читает старые SMS (`READ_SMS` отсутствует). | Опционально |
| `INTERNET` | Используется только при наличии опциональных ключей Gemini или IPQualityScore. | Опционально |

> **Никогда не запрашиваются:** `CALL_PHONE`, `WRITE_CONTACTS`, `RECORD_AUDIO`, `READ_CALL_LOG`, `READ_SMS` и службы специальных возможностей.

---

## Архитектура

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

## Сборка и тестирование

```bash
git clone https://github.com/rachosol/HyperShield.git
cd HyperShield
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

---

## Автор

Разработчик: **Ramiro Choperena**
Репозиторий: [https://github.com/rachosol/HyperShield](https://github.com/rachosol/HyperShield)
