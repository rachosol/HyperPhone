<div align="center">

<img src="../../app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png" alt="HyperShield Logo" width="96">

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

- **Onglet Filtrage :** État du rôle `ROLE_CALL_SCREENING`, compteurs en direct, historique groupé (`MAX(timestamp) DESC`) avec filtre **Alertes SMS**, alerte flottante en direct (Overlay) et Simulateur d'appels intégré. Les appels sortants (`DIRECTION_OUTGOING`) sont toujours ignorés.
- **Onglet Règles et Listes :** Liste noire/blanche, blocage intelligent (numéros masqués, internationaux/Wangiri, STIR/SHAKEN, appels suspects), **Bouclier Anti-Smishing SMS** (pré-filtre local + Gemini en arrière-plan), heures silencieuses et règles de préfixes personnalisés.
- **Onglet Paramètres :** Activation en un geste de `ROLE_CALL_SCREENING`, clés API gratuites optionnelles (Gemini + IPQualityScore avec cache local 30 jours) et raccourcis démarrage automatique, batterie et superposition sur Xiaomi HyperOS.

---

## 🤖 Extensions Gratuites Optionnelles 0 $/mois (Gemini & IPQualityScore + Cache 30 Jours)

Par défaut, **HyperShield** fonctionne **100 % hors ligne et gratuitement** grâce à son moteur local de règles intelligentes (préfixes, liste noire/blanche, Wangiri, STIR/SHAKEN et étiquettes réseau CNAP).

Vous pouvez configurer en option deux clés gratuites (sans carte bancaire) dans **Paramètres** — stockées **uniquement en local sur votre téléphone** :

1. **Clé API Gemini (`gemini-3.5-flash-lite`) — Appels et Bouclier Anti-Smishing SMS :** Ouvrez [Google AI Studio](https://aistudio.google.com/app/apikey), cliquez sur **« Create API key »** et collez la clé (`AIzaSy...`) dans **Paramètres → Clé API Gemini**. Sans facturation (*Set up billing*), c'est 100 % gratuit sans carte bancaire.
2. **Clé API IPQualityScore (1 000 requêtes gratuites/mois) + Cache Local 30 Jours :** Créez un compte gratuit sans carte sur [IPQualityScore](https://www.ipqualityscore.com/create-account), copiez votre clé (*Phone Number Validation API*) et collez-la dans **Paramètres → Clé API IPQualityScore**. Contacts, listes, étiquettes CNAP, préfixes Wangiri et numéros déjà mis en cache (< **30 jours**) consomment **0 appel API** ; seuls les inconnus non cachés interrogent l'API (timeout de **2,5 s** en appel réel / **5 s** dans le simulateur).
   - **Note importante (adresses personnelles) :** Si vous vous inscrivez avec un e-mail personnel (comme Gmail) et démarrez avec `0` crédit ou voyez `"insufficient credits"` lors du test de la clé, écrivez à `support@ipqualityscore.com` (ou via **Contact Us** sur leur portail) pour demander l'activation des **1 000 crédits mensuels** du forfait gratuit.

---

## Permissions Minimales et Transparentes

| Permission | Rôle | Requise ? |
| :--- | :--- | :---: |
| `BIND_SCREENING_SERVICE` (`ROLE_CALL_SCREENING`) | Permet à Android de confier le filtrage silencieux des appels entrants à HyperShield. | Oui |
| `READ_CONTACTS` | Consultation strictement en **lecture seule** (`ContactsContract.PhoneLookup`) pour reconnaître vos contacts enregistrés comme sûrs. | Recommandée |
| `POST_NOTIFICATIONS` | Affiche une alerte discrète pour les appels suspects ou les arnaques SMS (Smishing). | Optionnelle |
| `SYSTEM_ALERT_WINDOW` | Affiche la pilule d'alerte flottante en direct sur les appels entrants (même écran verrouillé). | Optionnelle |
| `RECEIVE_SMS` | Demandée uniquement si vous activez le **Bouclier Anti-Smishing SMS** dans Règles. Ne lit jamais l'historique SMS (`READ_SMS` absent). | Optionnelle |
| `INTERNET` | Utilisée uniquement si vous configurez une clé optionnelle Gemini ou IPQualityScore. | Optionnelle |

> **Jamais demandées :** Pas de `CALL_PHONE`, `WRITE_CONTACTS`, `RECORD_AUDIO`, `READ_CALL_LOG`, `READ_SMS` ni Service d'Accessibilité.

---

## Architecture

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
