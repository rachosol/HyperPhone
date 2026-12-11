<div align="center">

# HyperShield

**Ultraleichte Anrufer-ID & Stiller Spam-Filter (`ROLE_CALL_SCREENING`) für Android & Xiaomi HyperOS**

[English](../../README.md) | [Español](README.es.md) | [Português](README.pt.md) | [Français](README.fr.md) | **Deutsch** | [Italiano](README.it.md) | [简体中文](README.zh-CN.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [Русский](README.ru.md)

</div>

---

## Überblick

**HyperShield** (`com.rachosol.hypershield`) ist eine datenschutzfreundliche, ultraleichte App für **Anrufer-ID und stilles Spam-Filtering**, die nahtlos neben der nativen Telefon-App von Android oder Xiaomi HyperOS arbeitet. Über den offiziellen `CallScreeningService` (`ROLE_CALL_SCREENING`) prüft HyperShield eingehende Anrufe in Millisekunden, noch bevor das Telefon klingelt.

- **Kein Ballast:** Kein eigener Dialer, keine Kontaktverwaltung, keine Anrufaufzeichnung und kein Bedienungshilfe-Dienst.
- **100 % kostenlos & offline nutzbar:** Die lokale Heuristik prüft Sperr-/Positivliste, schreibgeschützte Kontakte, unterdrückte Nummern, internationale Vorwahlen, eigene Vorwahlregeln, Ruhezeiten, STIR/SHAKEN-Spoofing und CNAP-Schlüsselwörter ohne API-Key.
- **Optionale Gemini-KI:** Optionale Risikobewertung mit striktem 1,5-Sekunden-Timeout und sofortigem Offline-Fallback.

---

## Screenshots

| Filterung & Gruppierter Verlauf | Regeln & Listen | Einstellungen & HyperOS-Guide |
| :---: | :---: | :---: |
| ![Filterung](../screenshots/01_filtering.png) | ![Regeln und Listen](../screenshots/02_rules.png) | ![Einstellungen](../screenshots/03_settings.png) |

---

## Hauptfunktionen

- **Tab Filterung:** Live-Status für `ROLE_CALL_SCREENING`, Zähler für blockierte/verdächtige/erlaubte Anrufe, gruppierter Verlauf nach Rufnummer (`MAX(timestamp) DESC`) mit Zeitachse sowie integrierter Anruf-Simulator. Ausgehende Anrufe (`DIRECTION_OUTGOING`) werden stets ignoriert.
- **Tab Regeln & Listen:** Sperr- und Positivliste, intelligentes Blockieren (unterdrückte, internationale, unbekannte Anrufer, STIR/SHAKEN-Fehlschläge), Ruhezeiten und benutzerdefinierte Vorwahlregeln.
- **Tab Einstellungen:** Ein-Klick-Aktivierung für `ROLE_CALL_SCREENING`, Offline-/Gemini-KI-Umschaltung und Direktverknüpfungen für Autostart & Energiesparen unter Xiaomi HyperOS.

---

## 🤖 Optionale KI-Analyse (Kostenloser Gemini API-Schlüssel)

Standardmäßig arbeitet **HyperShield** **100 % offline und kostenlos** mit seiner lokalen Regel-Engine (Vorwahlen, Sperr-/Positivliste, STIR/SHAKEN und kommerzielle Schlüsselwörter).

Um die kontextbezogene Erkennung optional mit einem eigenen kostenlosen Schlüssel zu erweitern:

1. Öffnen Sie [Google AI Studio](https://aistudio.google.com/app/apikey) und melden Sie sich mit Ihrem Google-Konto an.
2. Klicken Sie auf **„Create API key“** und wählen Sie ein neues oder bestehendes Projekt.
3. Kopieren Sie den Schlüssel (`AIzaSy...`) und fügen Sie ihn unter **Einstellungen → Gemini API-Schlüssel** in HyperShield ein.

> **100 % Kostenlos & Privat:** Solange Sie keine Abrechnung (*Set up billing*) aktivieren, bleibt die Nutzung ohne Kreditkarte kostenlos. Ihr Schlüssel wird **ausschließlich lokal auf Ihrem Gerät** gespeichert.

---

## Minimale & Transparente Berechtigungen

| Berechtigung | Zweck | Erforderlich? |
| :--- | :--- | :---: |
| `BIND_SCREENING_SERVICE` (`ROLE_CALL_SCREENING`) | Ermöglicht Android die stille Prüfung eingehender Anrufe durch HyperShield. | Ja |
| `READ_CONTACTS` | Strikt **schreibgeschützte** Abfrage (`ContactsContract.PhoneLookup`), um gespeicherte Kontakte als sicher zu erkennen. | Empfohlen |
| `POST_NOTIFICATIONS` | Zeigt dezente Hinweise bei verdächtigen oder blockierten Anrufen an. | Optional |
| `INTERNET` | Wird ausschließlich genutzt, wenn die optionale Gemini-KI aktiviert ist. | Optional |

> **Niemals angefordert:** Kein `CALL_PHONE`, `WRITE_CONTACTS`, `RECORD_AUDIO`, `READ_CALL_LOG` und keine Bedienungshilfen.

---

## Architektur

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

## Build & Tests

```bash
git clone https://github.com/rachosol/HyperShield.git
cd HyperShield
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

---

## Autor

Entwickelt von **Ramiro Choperena**
Repository: [https://github.com/rachosol/HyperShield](https://github.com/rachosol/HyperShield)
