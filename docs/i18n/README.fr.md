<div align="center">

# HyperShield

**Identification d'Appels et Filtre Anti-Spam Silencieux (`ROLE_CALL_SCREENING`) pour Android et Xiaomi HyperOS**

[English](../../README.md) | [Español](README.es.md) | [Português](README.pt.md) | **Français** | [Deutsch](README.de.md) | [Italiano](README.it.md) | [简体中文](README.zh-CN.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [Русский](README.ru.md)

</div>

---

## Présentation

**HyperShield** (`com.rachosol.hypershield`) est une application ultra-légère d'**Identification d'Appels et de Filtrage Anti-Spam** respectueuse de la vie privée qui complète silencieusement le composeur natif d'Android ou de Xiaomi HyperOS. Grâce au service officiel `CallScreeningService` (`ROLE_CALL_SCREENING`), HyperShield analyse les appels entrants en quelques millisecondes avant même la sonnerie.

- **Zéro superflu :** Aucun composeur alternatif, aucun gestionnaire de contacts, aucun enregistrement d'appel et aucun Service d'Accessibilité.
- **100 % fonctionnel hors ligne et gratuit :** Le moteur heuristique local vérifie la liste noire/blanche, les contacts en lecture seule, les numéros masqués, les préfixes internationaux, les règles personnalisées, les heures silencieuses, STIR/SHAKEN et les mots-clés CNAP sans clé API.
- **Renfort Gemini IA optionnel :** Analyse de risque avec délai strict de 1,5 s et bascule immédiate sur le moteur local.

---

## Captures d'Écran

| Filtrage et Historique Groupé | Règles et Listes | Paramètres et Guide HyperOS |
| :---: | :---: | :---: |
| ![Filtrage](../screenshots/01_filtering.png) | ![Règles et Listes](../screenshots/02_rules.png) | ![Paramètres](../screenshots/03_settings.png) |

---

## Fonctionnalités Clés

- **Onglet Filtrage :** État du rôle `ROLE_CALL_SCREENING`, compteurs en direct, historique groupé par numéro (`MAX(timestamp) DESC`) avec chronologie complète et Simulateur d'appels intégré. Les appels sortants (`DIRECTION_OUTGOING`) sont toujours ignorés.
- **Onglet Règles et Listes :** Liste noire/blanche, blocage intelligent (numéros masqués, internationaux, inconnus, usurpation STIR/SHAKEN), heures silencieuses et règles de préfixes personnalisés.
- **Onglet Paramètres :** Activation en un geste de `ROLE_CALL_SCREENING`, bascule mode hors ligne / Gemini IA, et raccourcis dédiés au démarrage automatique et à la batterie sur Xiaomi HyperOS.

---

## 🤖 Analyse IA Optionnelle (Clé API Gemini gratuite)

Par défaut, **HyperShield** fonctionne **100 % hors ligne et gratuitement** grâce à son moteur local de règles intelligentes (préfixes, liste noire/blanche, STIR/SHAKEN et mots-clés commerciaux).

Pour enrichir l'analyse contextuelle de façon optionnelle avec votre propre clé gratuite :

1. Ouvrez [Google AI Studio](https://aistudio.google.com/app/apikey) et connectez-vous avec votre compte Google.
2. Cliquez sur **« Create API key »** et créez-la dans un projet nouveau ou existant.
3. Copiez la clé générée (`AIzaSy...`) et collez-la dans **Paramètres → Clé API Gemini** dans HyperShield.

> **100 % Gratuit et Privé :** Tant que vous n'activez pas la facturation (*Set up billing*), la clé reste gratuite sans carte bancaire. Elle est enregistrée **uniquement en local sur votre appareil**.

---

## Permissions Minimales et Transparentes

| Permission | Rôle | Requise ? |
| :--- | :--- | :---: |
| `BIND_SCREENING_SERVICE` (`ROLE_CALL_SCREENING`) | Permet à Android de confier le filtrage silencieux des appels entrants à HyperShield. | Oui |
| `READ_CONTACTS` | Consultation strictement en **lecture seule** (`ContactsContract.PhoneLookup`) pour reconnaître vos contacts enregistrés comme sûrs. | Recommandée |
| `POST_NOTIFICATIONS` | Affiche une alerte discrète lorsqu'un appel suspect ou bloqué est intercepté. | Optionnelle |
| `INTERNET` | Utilisée uniquement si l'analyse optionnelle Gemini IA est activée. | Optionnelle |

> **Jamais demandées :** Pas de `CALL_PHONE`, `WRITE_CONTACTS`, `RECORD_AUDIO`, `READ_CALL_LOG` ni Service d'Accessibilité.

---

## Architecture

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

## Compilation et Tests

```bash
git clone https://github.com/rachosol/HyperShield.git
cd HyperShield
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

---

## Auteur

Développé par **Ramiro Choperena**
Dépôt : [https://github.com/rachosol/HyperShield](https://github.com/rachosol/HyperShield)
