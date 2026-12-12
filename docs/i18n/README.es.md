<div align="center">

<img src="../../app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png" alt="HyperShield Logo" width="96">

# HyperShield

**Identificador de Llamadas y Filtro de Spam silencioso (`ROLE_CALL_SCREENING`) para Android y Xiaomi HyperOS**

[English](../../README.md) | **Español** | [Português](README.pt.md) | [Français](README.fr.md) | [Deutsch](README.de.md) | [Italiano](README.it.md) | [简体中文](README.zh-CN.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [Русский](README.ru.md)

</div>

---

## Descripción General

**HyperShield** (`com.rachosol.hypershield`) es una app ultraligera y privada de **Identificación de Llamadas y Filtro de Spam** que complementa silenciosamente al marcador nativo de Android o Xiaomi HyperOS. En lugar de sustituir tu app de Teléfono, HyperShield utiliza el servicio oficial `CallScreeningService` (`ROLE_CALL_SCREENING`) para analizar llamadas entrantes en milisegundos antes de que suene el dispositivo.

- **Sin funciones innecesarias:** Sin marcador propio, sin gestor de contactos, sin grabación de llamadas y sin Servicios de Accesibilidad.
- **100% funcional gratis y sin conexión:** Su motor heurístico local evalúa Lista Negra/Blanca, verificación de contactos de solo lectura, números ocultos/privados, prefijos internacionales, reglas por prefijo, Horario Silencioso, verificación STIR/SHAKEN y palabras clave CNAP sin requerir ninguna API Key.
- **Refuerzo opcional con Gemini IA:** Activa opcionalmente el análisis de riesgo con Gemini IA (tiempo límite estricto de 1,5 s y respaldo local instantáneo para nunca retrasar tus llamadas).

---

## Capturas de Pantalla

| Filtrado e Historial Agrupado | Reglas y Listas | Ajustes y Guía HyperOS |
| :---: | :---: | :---: |
| ![Filtrado](../screenshots/01_filtering.png) | ![Reglas y Listas](../screenshots/02_rules.png) | ![Ajustes](../screenshots/03_settings.png) |

---

## Características Principales

### 1. Filtrado (Pestaña Principal)
- **Estado de Protección y Contadores:** Visualiza al instante si `ROLE_CALL_SCREENING` está activo junto con los filtros de Bloqueadas, Sospechosas, Seguras y **Alertas SMS**.
- **Historial Agrupado de Llamadas y SMS:** Agrupa las llamadas filtradas y las alertas Anti-Smishing ordenadas por el evento más reciente (`MAX(timestamp) DESC`), con insignia de intentos y línea de tiempo cronológica detallada.
- **Aviso Flotante en Vivo (Overlay):** Tarjeta flotante opcional sobre la pantalla de llamada entrante (incluso bloqueada) para alertar al instante de llamadas Sospechosas o de Riesgo Alto.
- **Simulador de Llamadas Integrado:** Prueba cualquier número, etiqueta CNAP del operador o estado STIR/SHAKEN ejecutando exactamente la cascada real (incluyendo caché de 30 días, IPQualityScore y Gemini IA).
- **Llamadas Salientes Excluidas:** Las llamadas salientes (`DIRECTION_OUTGOING`) nunca son filtradas.

### 2. Reglas y Listas
- **Lista Negra y Lista Blanca:** Bloquea números molestos o confía permanentemente en contactos importantes con un toque.
- **Bloqueo Inteligente:** Bloquea números ocultos/privados, prefijos internacionales/Wangiri, suplantación STIR/SHAKEN y opcionalmente llamadas Sospechosas (Riesgo Medio).
- **Escudo Anti-Smishing en SMS (Opcional):** Receptor ligero en segundo plano que ignora contactos/lista blanca y aplica un pre-filtro local instantáneo (URLs, acortadores y señuelos como *4-72*, *DIAN*, *Nequi*, *Bancolombia*, *comparendos* o *paquete retenido*). Solo los SMS sospechosos se analizan en segundo plano con `gemini-3.5-flash-lite` y generan una alerta en **Alertas SMS**.
- **Horario Silencioso y Prefijos Personalizados:** Silencia desconocidos en tus horas de descanso y define reglas por prefijo (`+34 902*`, `800*`).

### 3. Ajustes y Optimización HyperOS
- **Activación Directa de `ROLE_CALL_SCREENING`:** Solicita el rol oficial de Identificador de llamadas y spam con un solo toque.
- **APIs Gratuitas ($0 USD/mes) + Caché Local de 30 Días:** Configura opcionalmente tu clave gratuita de Gemini (`gemini-3.5-flash-lite`) y/o IPQualityScore (1.000 consultas/mes) con caché Room de 30 días para que contactos, listas y números ya consultados consuman **0 llamadas API**.
- **Guía Rápida para Xiaomi HyperOS:** Accesos directos a Inicio Automático, Batería sin restricciones y Superposición en pantalla.
- **Soporte Multi-idioma (10 idiomas):** Español, inglés, portugués, francés, alemán, italiano, chino simplificado, japonés, coreano y ruso.

---

## 🤖 Potenciadores Opcionales $0 USD/mes (Claves Gratuitas Gemini e IPQualityScore + Caché 30 Días)

Por defecto, **HyperShield** funciona **100 % offline y gratis** mediante su motor local de reglas inteligentes (prefijos personalizados, lista negra/blanca, bloqueo de números ocultos/internacionales/Wangiri, verificación STIR/SHAKEN y etiquetas CNAP del operador).

Si deseas añadir inteligencia adicional a **$0 USD/mes (sin tarjeta de crédito)**, puedes configurar tus propias claves personales en **Ajustes** — ambas se guardan **únicamente de forma local en tu teléfono**:

### 1. API Key Gratuita de Gemini (`gemini-3.5-flash-lite`) — Análisis de Llamadas y Escudo Anti-Smishing SMS
1. Abre [Google AI Studio](https://aistudio.google.com/app/apikey) e inicia sesión con tu cuenta de Google.
2. Pulsa **"Create API key"** (Crear clave de API) y elige crearla en un proyecto nuevo o existente.
3. Copia la clave generada (`AIzaSy...`) y pégala en **Ajustes → API Key de Gemini** dentro de HyperShield.
4. **100 % Gratis:** Mientras no actives la facturación (*Set up billing*), funciona en el nivel gratuito sin costo ni tarjeta de crédito. Impulsa tanto el filtro de llamadas (límite 1,5 s) como el **Escudo Anti-Smishing en SMS**.

### 2. API Key Gratuita de IPQualityScore (1.000 consultas gratis/mes) + Caché Local de 30 Días
1. Abre [IPQualityScore](https://www.ipqualityscore.com/create-account) y crea una cuenta gratuita sin tarjeta de crédito.
2. Copia tu API Key privada desde el panel de IPQualityScore (*Phone Number Validation API*).
3. Pégala en **Ajustes → IPQualityScore API Key** y pulsa **Probar clave IPQS** para verificarla.
4. **Cascada Sin Desperdicio y Caché de 30 Días:** Contactos, Lista Blanca, Lista Negra, etiquetas CNAP, prefijos Wangiri y números consultados en los últimos **30 días** se deciden al instante en tu dispositivo con **0 consumo de API**. Solo los números desconocidos sin caché consultan IPQualityScore (timeout de **2.500 ms** en llamadas reales y **5.000 ms** en el Simulador/pruebas), guardando el resultado (limpio o fraude/VoIP) en Room por 30 días.
5. **Nota importante para correos personales:** Si te registras con un correo personal (como Gmail) e inicias con `0` créditos o al probar la clave aparece `"insufficient credits"`, escribe a `support@ipqualityscore.com` (o desde **Contact Us** en su portal) solicitando activar los **1.000 créditos mensuales** del plan gratuito.

---

## Permisos Mínimos y Transparentes

HyperShield solicita estrictamente los permisos indispensables para el filtrado silencioso y los escudos opcionales:

| Permiso | Propósito | ¿Necesario? |
| :--- | :--- | :---: |
| `BIND_SCREENING_SERVICE` (`ROLE_CALL_SCREENING`) | Permite que Android delegue la evaluación de llamadas entrantes a HyperShield. | Sí |
| `READ_CONTACTS` | Consulta estrictamente de **solo lectura** (`ContactsContract.PhoneLookup`) para reconocer a tus contactos guardados como seguros. Nunca modifica ni exporta contactos. | Recomendado |
| `POST_NOTIFICATIONS` | Muestra avisos discretos cuando se detecta una llamada sospechosa o un SMS de smishing. | Opcional |
| `SYSTEM_ALERT_WINDOW` | Muestra la píldora flotante en vivo sobre la pantalla de llamada entrante (incluso bloqueada). | Opcional |
| `RECEIVE_SMS` | Se solicita en tiempo de ejecución **solo** si activas el **Escudo Anti-Smishing en SMS** en Reglas. Nunca lee tu historial antiguo (`READ_SMS` no está declarado). | Opcional |
| `INTERNET` | Solo se utiliza si configuras opcionalmente claves de Gemini IA o IPQualityScore. Inactivo en modo offline. | Opcional |

> **Permisos que HyperShield NUNCA pide:** Sin `CALL_PHONE`, sin `WRITE_CONTACTS`, sin `RECORD_AUDIO`, sin `READ_CALL_LOG`, sin `READ_SMS`, sin Accesibilidad y sin servicios en primer plano de grabación.

---

## Arquitectura

```text
app/src/main/java/com/rachosol/hypershield/
├── HyperShieldApp.kt                 # Canales de notificación, Room y clientes
├── MainActivity.kt                   # Interfaz adaptativa de 3 pestañas
├── ai/
│   ├── GeminiCallRiskClassifier.kt   # Clasificador Gemini IA (gemini-3.5-flash-lite, timeout 1.5s)
│   └── SmsSmishingAnalyzer.kt        # Pre-filtro SMS local + analizador JSON Gemini en segundo plano
├── data/
│   ├── local/                        # Room DB v2 (CallLog, SmartBlockRule, SpamReputation, PhoneReputationCache)
│   ├── network/                      # IpQualityScoreClient (timeout 1.2s, normalización E.164)
│   ├── preferences/                  # Preferencias DataStore (claves guardadas solo en el teléfono)
│   └── repository/                   # HyperShieldRepository y cascada sin desperdicio
├── service/
│   ├── HyperCallScreeningService.kt  # Servicio oficial CallScreeningService
│   ├── CallerAlertOverlayService.kt  # Alerta flotante en vivo sobre llamada entrante
│   └── SmsSmishingReceiver.kt        # Receptor opcional Anti-Smishing en SMS
└── ui/
    ├── HyperShieldViewModel.kt       # Estado reactivo, filtro Alertas SMS y Simulador
    ├── components/                   # Componentes Material 3 y tarjeta de créditos
    ├── screens/                      # FilteringScreen, RulesAndListsScreen, SettingsScreen
    └── theme/                        # Tema Material 3 HyperShieldTheme
```

---

## Compilación y Pruebas

```bash
git clone https://github.com/rachosol/HyperShield.git
cd HyperShield

# Restaurar debug.keystore local (necesario una sola vez tras clonar)
tr -d '\n\r ' < debug.keystore.base64 | base64 --decode > debug.keystore

./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest :app:lintDebug
./gradlew :app:recordRoborazziDebug --tests "com.rachosol.hypershield.ScreenshotGeneratorTest"
```

---

## Autor

Desarrollado por **Ramiro Choperena**
Repositorio: [https://github.com/rachosol/HyperShield](https://github.com/rachosol/HyperShield)
