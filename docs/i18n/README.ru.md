<div align="center">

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

- **Вкладка «Фильтрация»:** статус роли `ROLE_CALL_SCREENING`, счётчики в реальном времени, сгруппированная история по номерам (`MAX(timestamp) DESC`) с полной хронологией и встроенный симулятор звонков. Исходящие вызовы (`DIRECTION_OUTGOING`) всегда игнорируются.
- **Вкладка «Правила и списки»:** чёрный и белый списки, умная блокировка (скрытые, международные, неизвестные номера, подмена STIR/SHAKEN), Тихие часы и правила по префиксам.
- **Вкладка «Настройки»:** активация `ROLE_CALL_SCREENING` в одно нажатие, переключение между офлайн-режимом и Gemini ИИ, а также быстрые переходы к автозапуску и контролю активности в Xiaomi HyperOS.

---

## 🤖 Опциональный ИИ-анализ (Бесплатный API-ключ Gemini)

По умолчанию **HyperShield** работает **100% офлайн и бесплатно** на базе локального движка умных правил (префиксы, чёрный/белый списки, STIR/SHAKEN и коммерческие ключевые слова).

При желании вы можете дополнительно усилить контекстный анализ с помощью собственного бесплатного ключа за 3 шага:

1. Откройте [Google AI Studio](https://aistudio.google.com/app/apikey) и войдите в аккаунт Google.
2. Нажмите **«Create API key»** и создайте ключ в новом или существующем проекте.
3. Скопируйте полученный ключ (`AIzaSy...`) и вставьте его в **Настройки → API-ключ Gemini** в HyperShield.

> **100% Бесплатно и Приватно:** Пока вы не включите оплату (*Set up billing*), ключ работает на бесплатном тарифе без привязки карты. Ключ хранится **исключительно локально на вашем устройстве**.

---

## Минимальные и прозрачные разрешения

| Разрешение | Назначение | Обязательно? |
| :--- | :--- | :---: |
| `BIND_SCREENING_SERVICE` (`ROLE_CALL_SCREENING`) | Позволяет Android делегировать тихую проверку входящих вызовов HyperShield. | Да |
| `READ_CONTACTS` | Строго **только чтение** (`ContactsContract.PhoneLookup`) для распознавания сохранённых контактов как безопасных. | Рекомендуется |
| `POST_NOTIFICATIONS` | Показывает ненавязчивые уведомления о заблокированных или подозрительных звонках. | Опционально |
| `INTERNET` | Используется только при включении опциональной проверки Gemini ИИ. | Опционально |

> **Никогда не запрашиваются:** `CALL_PHONE`, `WRITE_CONTACTS`, `RECORD_AUDIO`, `READ_CALL_LOG` и службы специальных возможностей.

---

## Архитектура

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
