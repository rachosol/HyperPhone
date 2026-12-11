<div align="center">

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

- **Scheda Filtraggio:** Stato live del ruolo `ROLE_CALL_SCREENING`, contatori in tempo reale, cronologia raggruppata per numero (`MAX(timestamp) DESC`) con timeline cronologica e Simulatore di Chiamate integrato. Le chiamate in uscita (`DIRECTION_OUTGOING`) vengono sempre ignorate.
- **Scheda Regole e Liste:** Lista Nera e Lista Bianca, blocco intelligente (numeri nascosti, internazionali, sconosciuti e spoofing STIR/SHAKEN), Orario Silenzioso e regole per prefissi personalizzati.
- **Scheda Impostazioni:** Attivazione rapida di `ROLE_CALL_SCREENING`, scelta tra modalità offline e Gemini IA, e scorciatoie per Avvio Automatico e Batteria su Xiaomi HyperOS.

---

## 🤖 Analisi IA Opzionale (API Key Gemini gratuita)

Per impostazione predefinita, **HyperShield** funziona **100% offline e gratis** tramite il proprio motore locale di regole intelligenti (prefissi, lista nera/bianca, STIR/SHAKEN e parole chiave commerciali).

Se desideri potenziare opzionalmente l'analisi contestuale con la tua chiave gratuita, segui questi 3 passaggi:

1. Apri [Google AI Studio](https://aistudio.google.com/app/apikey) e accedi con il tuo account Google.
2. Fai clic su **"Create API key"** (Crea chiave API) e scegli un progetto nuovo o esistente.
3. Copia la chiave generata (`AIzaSy...`) e incollala in **Impostazioni → Chiave API Gemini** su HyperShield.

> **100% Gratis e Privato:** Finché non attivi la fatturazione (*Set up billing*), la chiave funziona gratuitamente senza carta di credito. La chiave viene salvata **esclusivamente in locale sul tuo dispositivo**.

---

## Permessi Minimi e Trasparenti

| Permesso | Scopo | Richiesto? |
| :--- | :--- | :---: |
| `BIND_SCREENING_SERVICE` (`ROLE_CALL_SCREENING`) | Consente ad Android di delegare a HyperShield il filtraggio silenzioso delle chiamate in arrivo. | Sì |
| `READ_CONTACTS` | Consultazione rigorosamente in **sola lettura** (`ContactsContract.PhoneLookup`) per riconoscere i contatti salvati come sicuri. | Consigliato |
| `POST_NOTIFICATIONS` | Mostra avvisi discreti per chiamate sospette o bloccate. | Opzionale |
| `INTERNET` | Usato esclusivamente se si attiva la classificazione opzionale Gemini IA. | Opzionale |

> **Mai richiesti:** Nessun `CALL_PHONE`, `WRITE_CONTACTS`, `RECORD_AUDIO`, `READ_CALL_LOG` o Servizio di Accessibilità.

---

## Architettura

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
