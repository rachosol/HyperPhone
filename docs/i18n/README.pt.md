<div align="center">

<img src="../../app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png" alt="HyperShield Logo" width="96">

# HyperShield

**Identificador de Chamadas e Filtro de Spam Silencioso (`ROLE_CALL_SCREENING`) para Android e Xiaomi HyperOS**

[English](../../README.md) | [Español](README.es.md) | **Português** | [Français](README.fr.md) | [Deutsch](README.de.md) | [Italiano](README.it.md) | [简体中文](README.zh-CN.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [Русский](README.ru.md)

</div>

---

## Visão Geral

**HyperShield** (`com.rachosol.hypershield`) é um aplicativo ultraleve e focado em privacidade para **Identificação de Chamadas e Filtro de Spam** que atua silenciosamente junto ao discador nativo do Android ou Xiaomi HyperOS. Utilizando o serviço oficial `CallScreeningService` (`ROLE_CALL_SCREENING`), o HyperShield avalia chamadas recebidas em milissegundos antes mesmo de o telefone tocar.

- **Sem excessos:** Sem discador próprio, sem gerenciador de contatos, sem gravação de chamadas e sem Serviços de Acessibilidade.
- **100% gratuito e offline:** Motor heurístico local que avalia Lista Negra/Branca, verificação somente leitura de contatos, números ocultos, prefixos internacionais, regras personalizadas, Horário Silencioso, STIR/SHAKEN e palavras-chave CNAP sem exigir API Key.
- **Reforço opcional com Gemini IA:** Classificação de risco com tempo limite estrito de 1,5 s e retorno imediato ao motor local.

---

## Capturas de Tela

| Filtragem e Histórico Agrupado | Regras e Listas | Configurações e Guia HyperOS |
| :---: | :---: | :---: |
| ![Filtragem](../screenshots/01_filtering.png) | ![Regras e Listas](../screenshots/02_rules.png) | ![Configurações](../screenshots/03_settings.png) |

---

## Principais Recursos

- **Aba Filtragem:** Status da proteção `ROLE_CALL_SCREENING`, contadores em tempo real, histórico agrupado por número (`MAX(timestamp) DESC`) com filtro **Alertas SMS**, alerta flutuante ao vivo (Overlay) e Simulador de Chamadas integrado. Chamadas efetuadas (`DIRECTION_OUTGOING`) são sempre ignoradas.
- **Aba Regras e Listas:** Lista Negra e Lista Branca, bloqueio inteligente (números ocultos, internacionais/Wangiri, STIR/SHAKEN e suspeitas), **Escudo Anti-Smishing em SMS** (pré-filtro local + Gemini em segundo plano), Horário Silencioso e regras de prefixos personalizados.
- **Aba Configurações:** Ativação rápida do papel `ROLE_CALL_SCREENING`, chaves gratuitas opcionais (Gemini + IPQualityScore com cache local de 30 dias) e atalhos para Início Automático, Bateria e Sobreposição no Xiaomi HyperOS.

---

## 🤖 Recursos Opcionais $0/mês (Chaves Gratuitas Gemini & IPQualityScore + Cache 30 Dias)

Por padrão, o **HyperShield** funciona **100% offline e grátis** usando seu motor local de regras inteligentes (prefixos, lista negra/branca, Wangiri, STIR/SHAKEN e etiquetas CNAP da operadora).

Você pode configurar opcionalmente duas chaves gratuitas (sem cartão de crédito) em **Configurações** — ambas ficam salvas **apenas localmente no seu telefone**:

1. **Gemini API Key (`gemini-3.5-flash-lite`) — Chamadas e Anti-Smishing SMS:** Abra o [Google AI Studio](https://aistudio.google.com/app/apikey), clique em **"Create API key"** e cole a chave (`AIzaSy...`) em **Configurações → API Key do Gemini**. Enquanto não ativar o faturamento (*Set up billing*), é 100% gratuito sem cartão de crédito.
2. **IPQualityScore API Key (1.000 consultas grátis/mês) + Cache Local de 30 Dias:** Crie sua conta gratuita sem cartão em [IPQualityScore](https://www.ipqualityscore.com/create-account), copie sua chave (*Phone Number Validation API*) e cole em **Configurações → IPQualityScore API Key**. Contatos, listas, etiquetas CNAP, prefixos Wangiri e números já consultados nos últimos **30 dias** usam **0 consultas de API**; apenas desconhecidos sem cache consultam (timeout de **2,5 s** em chamadas reais / **5 s** no simulador).
   - **Nota importante (e-mails pessoais):** Se você se cadastrar com um e-mail pessoal (como Gmail) e começar com `0` créditos ou aparecer `"insufficient credits"` ao testar a chave, escreva para `support@ipqualityscore.com` (ou via **Contact Us** no portal) solicitando a ativação dos **1.000 créditos mensais** do plano gratuito.

---

## Permissões Mínimas e Transparentes

| Permissão | Finalidade | Necessária? |
| :--- | :--- | :---: |
| `BIND_SCREENING_SERVICE` (`ROLE_CALL_SCREENING`) | Permite que o Android delegue a triagem silenciosa de chamadas recebidas. | Sim |
| `READ_CONTACTS` | Consulta estritamente **somente leitura** (`ContactsContract.PhoneLookup`) para reconhecer contatos salvos como seguros. | Recomendada |
| `POST_NOTIFICATIONS` | Exibe alertas discretos para chamadas suspeitas ou golpes por SMS (Smishing). | Opcional |
| `SYSTEM_ALERT_WINDOW` | Exibe o aviso flutuante sobre chamadas recebidas (inclusive com a tela bloqueada). | Opcional |
| `RECEIVE_SMS` | Solicitada apenas se você ativar o **Escudo Anti-Smishing (SMS)** em Regras. Nunca lê SMS antigos (`READ_SMS` ausente). | Opcional |
| `INTERNET` | Usada apenas se você configurar chaves opcionais do Gemini ou IPQualityScore. | Opcional |

> **Nunca solicitadas:** Sem `CALL_PHONE`, `WRITE_CONTACTS`, `RECORD_AUDIO`, `READ_CALL_LOG`, `READ_SMS` ou Serviços de Acessibilidade.

---

## Arquitetura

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

## Compilação e Testes

```bash
git clone https://github.com/rachosol/HyperShield.git
cd HyperShield
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

---

## Autor

Desenvolvido por **Ramiro Choperena**
Repositório: [https://github.com/rachosol/HyperShield](https://github.com/rachosol/HyperShield)
