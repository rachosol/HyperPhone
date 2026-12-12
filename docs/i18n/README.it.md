<div align="center">

<img src="../../app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png" alt="HyperShield Logo" width="96">

# HyperShield

**Identificativo Chiamante e Filtro Spam Silenzioso (`ROLE_CALL_SCREENING`) per Android e Xiaomi HyperOS**

[English](../../README.md) | [Español](README.es.md) | [Português](README.pt.md) | [Français](README.fr.md) | [Deutsch](README.de.md) | **Italiano** | [简体中文](README.zh-CN.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [Русский](README.ru.md)

</div>

---

## Panoramica

**HyperShield** (`com.rachosol.hypershield`) è un'app ultraleggera orientata alla privacy per l'**Identificazione Chiamante e il Filtro Spam Silenzioso**, progettata per affiancare il dialer nativo di Android o Xiaomi HyperOS. Grazie al servizio ufficiale `CallScreeningService` (`ROLE_CALL_SCREENING`), HyperShield valuta le chiamate in ingresso in pochi millisecondi prima ancora che il telefono squilli.

- **Zero funzioni superflue:** Nessun dialer sostitutivo, nessun gestore contatti, nessuna registrazione chiamate e nessun Servizio di Accessibilità.
- **100% gratis e offline:** Motore euristico locale con Lista Nera/Bianca, verifica contatti in sola lettura, numeri nascosti, prefissi internazionali, regole personalizzate, Orario Silenzioso, STIR/SHAKEN e parole chiave CNAP senza API Key.
- **Supporto opzionale Gemini IA:** Classificazione del rischio con timeout rigoroso di 1,5 s e ritorno immediato al motore locale.

---

## Screenshot

| Filtraggio e Cronologia Raggruppata | Regole e Liste | Impostazioni e Guida HyperOS |
| :---: | :---: | :---: |
| ![Filtraggio](../screenshots/01_filtering.png) | ![Regole e Liste](../screenshots/02_rules.png) | ![Impostazioni](../screenshots/03_settings.png) |

---

## Funzionalità Principali

- **Scheda Filtraggio:** Stato live del ruolo `ROLE_CALL_SCREENING`, contatori in tempo reale, cronologia raggruppata (`MAX(timestamp) DESC`) con filtro **Avvisi SMS**, avviso flottante dal vivo (Overlay) e Simulatore di Chiamate integrato. Le chiamate in uscita (`DIRECTION_OUTGOING`) vengono sempre ignorate.
- **Scheda Regole e Liste:** Lista Nera e Lista Bianca, blocco intelligente (numeri nascosti, internazionali/Wangiri, STIR/SHAKEN, chiamate sospette), **Scudo Anti-Smishing SMS** (pre-filtro locale + Gemini in background), Orario Silenzioso e regole per prefissi personalizzati.
- **Scheda Impostazioni:** Attivazione rapida di `ROLE_CALL_SCREENING`, chiavi gratuite opzionali (Gemini + IPQualityScore con cache locale 30 giorni) e scorciatoie per Avvio Automatico, Batteria e Sovrapposizione su Xiaomi HyperOS.

---

## 🤖 Potenziamenti Opzionali 0 €/mese (Chiavi Gratuite Gemini & IPQualityScore + Cache 30 Giorni)

Per impostazione predefinita, **HyperShield** funziona **100% offline e gratis** tramite il proprio motore locale di regole intelligenti (prefissi, lista nera/bianca, Wangiri, STIR/SHAKEN ed etichette operatore CNAP).

Puoi configurare opzionalmente due chiavi gratuite (senza carta di credito) in **Impostazioni** — entrambe salvate **esclusivamente in locale sul tuo telefono**:

1. **Chiave API Gemini (`gemini-3.5-flash-lite`) — Chiamate e Scudo Anti-Smishing SMS:** Apri [Google AI Studio](https://aistudio.google.com/app/apikey), clicca **"Create API key"** e incolla la chiave (`AIzaSy...`) in **Impostazioni → Chiave API Gemini**. Senza fatturazione (*Set up billing*) è 100% gratis senza carta di credito.
2. **Chiave API IPQualityScore (1.000 controlli gratis/mese) + Cache Locale 30 Giorni:** Crea un account gratuito senza carta su [IPQualityScore](https://www.ipqualityscore.com/create-account), copia la tua chiave (*Phone Number Validation API*) e incollala in **Impostazioni → Chiave API IPQualityScore**. Contatti, liste, etichette CNAP, prefissi Wangiri e numeri in cache (< **30 giorni**) usano **0 richieste API**; solo i numeri sconosciuti senza cache vengono verificati (timeout **2,5 s** in chiamata reale / **5 s** nel simulatore).
   - **Nota importante (email personali):** Se ti registri con un'email personale (come Gmail) e inizi con `0` crediti o appare `"insufficient credits"` testando la chiave, scrivi a `support@ipqualityscore.com` (o da **Contact Us** sul portale) chiedendo di attivare i **1.000 crediti mensili** del piano gratuito.

---

## Permessi Minimi e Trasparenti

| Permesso | Scopo | Richiesto? |
| :--- | :--- | :---: |
| `BIND_SCREENING_SERVICE` (`ROLE_CALL_SCREENING`) | Consente ad Android di delegare a HyperShield il filtraggio silenzioso delle chiamate in arrivo. | Sì |
| `READ_CONTACTS` | Consultazione rigorosamente in **sola lettura** (`ContactsContract.PhoneLookup`) per riconoscere i contatti salvati come sicuri. | Consigliato |
| `POST_NOTIFICATIONS` | Mostra avvisi discreti per chiamate sospette o SMS di smishing. | Opzionale |
| `SYSTEM_ALERT_WINDOW` | Mostra l'avviso flottante dal vivo sopra le chiamate in arrivo (anche a schermo bloccato). | Opzionale |
| `RECEIVE_SMS` | Richiesto solo se attivi lo **Scudo Anti-Smishing SMS** in Regole. Non legge mai i vecchi SMS (`READ_SMS` assente). | Opzionale |
| `INTERNET` | Usato esclusivamente se configuri le chiavi opzionali Gemini o IPQualityScore. | Opzionale |

> **Mai richiesti:** Nessun `CALL_PHONE`, `WRITE_CONTACTS`, `RECORD_AUDIO`, `READ_CALL_LOG`, `READ_SMS` o Servizio di Accessibilità.

---

## Architettura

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

## Compilazione e Test

```bash
git clone https://github.com/rachosol/HyperShield.git
cd HyperShield
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

---

## Autore

Sviluppato da **Ramiro Choperena**
Repository: [https://github.com/rachosol/HyperShield](https://github.com/rachosol/HyperShield)
