<div align="center">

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
- **Estado de Protección y Contadores:** Visualiza al instante si `ROLE_CALL_SCREENING` está activo junto con los contadores de Bloqueadas, Sospechosas y Permitidas.
- **Historial Agrupado por Número:** Agrupa las llamadas filtradas por número ordenadas por el intento más reciente (`MAX(timestamp) DESC`), con insignia de intentos y línea de tiempo cronológica detallada.
- **Simulador de Llamadas Integrado:** Prueba cualquier número, etiqueta CNAP o estado STIR/SHAKEN desde la app. Muestra el veredicto, la regla activada y la explicación en el mismo modal y guarda el registro automáticamente.
- **Llamadas Salientes Excluidas:** Las llamadas salientes (`DIRECTION_OUTGOING`) nunca son filtradas.

### 2. Reglas y Listas
- **Lista Negra y Lista Blanca:** Bloquea números molestos o confía permanentemente en contactos importantes con un toque.
- **Bloqueo Inteligente:** Bloquea números ocultos/privados, prefijos internacionales, desconocidos (no guardados en contactos) e intentos de suplantación STIR/SHAKEN.
- **Horario Silencioso:** Silencia automáticamente llamadas desconocidas durante tus horas de descanso.
- **Reglas de Prefijos Personalizados:** Define reglas por prefijo (ej. `+34 902*`, `800*`) con acción Permitir, Avisar o Bloquear.

### 3. Ajustes y Optimización HyperOS
- **Activación Directa de `ROLE_CALL_SCREENING`:** Solicita el rol oficial de Identificador de llamadas y spam con un solo toque.
- **Modo Offline o Gemini IA:** Elige entre filtrado local 100% privado sin red o clasificación asistida por IA.
- **Guía Rápida para Xiaomi HyperOS:** Accesos directos a Inicio Automático y Ahorro de Batería para garantizar que el filtro permanezca activo en segundo plano.
- **Soporte Multi-idioma (10 idiomas):** Español, inglés, portugués, francés, alemán, italiano, chino simplificado, japonés, coreano y ruso.

---

## 🤖 Análisis IA Opcional (API Key gratuita de Gemini)

Por defecto, **HyperShield** funciona **100 % offline y gratis** mediante su motor local de reglas inteligentes (prefijos personalizados, lista negra/blanca, bloqueo de números ocultos e internacionales, verificación STIR/SHAKEN y palabras clave CNAP).

Si deseas potenciar opcionalmente el análisis contextual con Gemini IA, puedes configurar tu propia clave gratuita en 3 pasos:

1. Abre [Google AI Studio](https://aistudio.google.com/app/apikey) e inicia sesión con tu cuenta de Google.
2. Pulsa **"Create API key"** (Crear clave de API) y elige crearla en un proyecto nuevo o existente.
3. Copia la clave generada (`AIzaSy...`) y pégala en **Ajustes → API Key de Gemini** dentro de HyperShield.

> **100 % Gratis y Privado:** Mientras no actives la facturación (*Set up billing*), la clave funciona en el nivel gratuito sin costo ni tarjeta de crédito. Tu clave se guarda **únicamente de forma local en tu dispositivo** y nunca se comparte con terceros.

---

## Permisos Mínimos y Transparentes

HyperShield solicita estrictamente los permisos indispensables para el filtrado silencioso:

| Permiso | Propósito | ¿Necesario? |
| :--- | :--- | :---: |
| `BIND_SCREENING_SERVICE` (`ROLE_CALL_SCREENING`) | Permite que Android delegue la evaluación de llamadas entrantes a HyperShield. | Sí |
| `READ_CONTACTS` | Consulta estrictamente de **solo lectura** (`ContactsContract.PhoneLookup`) para reconocer a tus contactos guardados como seguros. Nunca modifica ni exporta contactos. | Recomendado |
| `POST_NOTIFICATIONS` | Muestra avisos discretos cuando se bloquea o detecta una llamada sospechosa. | Opcional |
| `INTERNET` | Solo se utiliza si activas el análisis opcional con Gemini IA. Inactivo en modo offline. | Opcional |

> **Permisos que HyperShield NUNCA pide:** Sin `CALL_PHONE`, sin `WRITE_CONTACTS`, sin `RECORD_AUDIO`, sin `READ_CALL_LOG`, sin Accesibilidad y sin servicios en primer plano de grabación.

---

## Arquitectura

```text
app/src/main/java/com/rachosol/hypershield/
├── HyperShieldApp.kt                 # Canales de notificación e inicialización
├── MainActivity.kt                   # Interfaz adaptativa de 3 pestañas
├── ai/
│   ├── AppCheckConfig.kt             # Configuración de Firebase App Check
│   └── GeminiCallRiskClassifier.kt   # Clasificador Gemini IA (timeout 1.5s + respaldo local)
├── data/
│   ├── local/                        # Base de datos Room (CallLog, SmartBlockRule, SpamReputation)
│   ├── preferences/                  # Preferencias DataStore
│   └── repository/                   # HyperShieldRepository y motor de filtrado en 8 pasos
├── service/
│   └── HyperCallScreeningService.kt  # Servicio oficial CallScreeningService
└── ui/
    ├── HyperShieldViewModel.kt       # Estado Reactivo y Simulador de llamadas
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
