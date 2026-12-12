<div align="center">

<img src="../../app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png" alt="HyperShield Logo" width="96">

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

- **Tab Filterung:** Live-Status für `ROLE_CALL_SCREENING`, Zähler, gruppierter Verlauf (`MAX(timestamp) DESC`) mit Filter **SMS-Warnungen**, schwebende Live-Warnung (Overlay) und integrierter Anruf-Simulator. Ausgehende Anrufe (`DIRECTION_OUTGOING`) werden stets ignoriert.
- **Tab Regeln & Listen:** Sperr- und Positivliste, intelligentes Blockieren (unterdrückte, internationale/Wangiri, STIR/SHAKEN, verdächtige Anrufe), **Anti-Smishing-SMS-Schutz** (lokaler Vorfilter + Gemini im Hintergrund), Ruhezeiten und benutzerdefinierte Vorwahlregeln.
- **Tab Einstellungen:** Ein-Klick-Aktivierung für `ROLE_CALL_SCREENING`, optionale kostenlose API-Schlüssel (Gemini + IPQualityScore mit lokalem 30-Tage-Cache) sowie Direktverknüpfungen für Autostart, Akku und Overlay unter Xiaomi HyperOS.

---

## 🤖 Optionale 0-€/Monat-Erweiterungen (Kostenlose Gemini- & IPQualityScore-Schlüssel + 30-Tage-Cache)

Standardmäßig arbeitet **HyperShield** **100 % offline und kostenlos** mit seiner lokalen Regel-Engine (Vorwahlen, Sperr-/Positivliste, Wangiri, STIR/SHAKEN und CNAP-Netzbetreiberlabels).

In **Einstellungen** können Sie optional zwei kostenlose Schlüssel (ohne Kreditkarte) hinterlegen — beide werden **ausschließlich lokal auf Ihrem Gerät** gespeichert:

1. **Gemini API-Schlüssel (`gemini-3.5-flash-lite`) — Anrufe & Anti-Smishing-SMS:** Öffnen Sie [Google AI Studio](https://aistudio.google.com/app/apikey), klicken Sie auf **„Create API key“** und fügen Sie den Schlüssel (`AIzaSy...`) unter **Einstellungen → Gemini API-Schlüssel** ein. Ohne Abrechnung (*Set up billing*) 100 % kostenlos ohne Kreditkarte.
2. **IPQualityScore API-Schlüssel (1.000 kostenlose Abfragen/Monat) + 30-Tage-Cache:** Erstellen Sie ein kostenloses Konto ohne Kreditkarte auf [IPQualityScore](https://www.ipqualityscore.com/create-account), kopieren Sie Ihren Schlüssel (*Phone Number Validation API*) und fügen Sie ihn unter **Einstellungen → IPQualityScore API-Schlüssel** ein. Kontakte, Listen, CNAP-Labels, Wangiri-Vorwahlen und bereits gecachte Nummern (< **30 Tage**) verbrauchen **0 API-Aufrufe**; nur unbekannte Nummern werden abgefragt (**2,5 s** Timeout bei Echtzeitanrufen / **5 s** im Simulator).
   - **Wichtiger Hinweis (private E-Mail-Adressen):** Wenn Sie sich mit einer privaten E-Mail (z. B. Gmail) anmelden und mit `0` Credits starten oder beim Schlüsseltest `"insufficient credits"` erscheint, schreiben Sie an `support@ipqualityscore.com` (oder über **Contact Us** im Portal) und bitten Sie um Freischaltung der **1.000 kostenlosen Monats-Credits**.

---

## Minimale & Transparente Berechtigungen

| Berechtigung | Zweck | Erforderlich? |
| :--- | :--- | :---: |
| `BIND_SCREENING_SERVICE` (`ROLE_CALL_SCREENING`) | Ermöglicht Android die stille Prüfung eingehender Anrufe durch HyperShield. | Ja |
| `READ_CONTACTS` | Strikt **schreibgeschützte** Abfrage (`ContactsContract.PhoneLookup`), um gespeicherte Kontakte als sicher zu erkennen. | Empfohlen |
| `POST_NOTIFICATIONS` | Zeigt dezente Hinweise bei verdächtigen Anrufen oder Smishing-SMS an. | Optional |
| `SYSTEM_ALERT_WINDOW` | Zeigt die schwebende Live-Warnung über eingehenden Anrufen (auch im Sperrbildschirm). | Optional |
| `RECEIVE_SMS` | Wird erst angefordert, wenn Sie den **Anti-Smishing-SMS-Schutz** unter Regeln aktivieren. Liest nie alte SMS (`READ_SMS` nicht vorhanden). | Optional |
| `INTERNET` | Wird ausschließlich genutzt, wenn optionale Gemini- oder IPQualityScore-Schlüssel hinterlegt sind. | Optional |

> **Niemals angefordert:** Kein `CALL_PHONE`, `WRITE_CONTACTS`, `RECORD_AUDIO`, `READ_CALL_LOG`, `READ_SMS` und keine Bedienungshilfen.

---

## Architektur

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
