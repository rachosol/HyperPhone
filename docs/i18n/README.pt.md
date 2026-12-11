<div align="center">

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

- **Aba Filtragem:** Status da proteção `ROLE_CALL_SCREENING`, contadores em tempo real, histórico agrupado por número (`MAX(timestamp) DESC`) com linha do tempo detalhada e Simulador de Chamadas integrado. Chamadas efetuadas (`DIRECTION_OUTGOING`) são sempre ignoradas.
- **Aba Regras e Listas:** Lista Negra e Lista Branca, bloqueio inteligente (números ocultos, internacionais, desconhecidos e falhas STIR/SHAKEN), Horário Silencioso e regras de prefixos personalizados.
- **Aba Configurações:** Ativação rápida do papel `ROLE_CALL_SCREENING`, alternância entre modo offline e Gemini IA, e atalhos rápidos para Início Automático e Bateria no Xiaomi HyperOS.

---

## 🤖 Análise de IA Opcional (API Key gratuita do Gemini)

Por padrão, o **HyperShield** funciona **100% offline e grátis** usando seu motor local de regras inteligentes (prefixos, lista negra/branca, STIR/SHAKEN e palavras-chave comerciais).

Se desejar potencializar opcionalmente a análise contextual com sua própria chave gratuita, siga estes 3 passos:

1. Abra o [Google AI Studio](https://aistudio.google.com/app/apikey) e faça login com sua conta Google.
2. Clique em **"Create API key"** (Criar chave de API) e escolha um projeto novo ou existente.
3. Copie a chave gerada (`AIzaSy...`) e cole em **Configurações → API Key do Gemini** no HyperShield.

> **100% Grátis e Privado:** Enquanto você não ativar o faturamento (*Set up billing*), a chave funciona gratuitamente sem cartão de crédito. Sua chave fica salva **apenas localmente no seu dispositivo**.

---

## Permissões Mínimas e Transparentes

| Permissão | Finalidade | Necessária? |
| :--- | :--- | :---: |
| `BIND_SCREENING_SERVICE` (`ROLE_CALL_SCREENING`) | Permite que o Android delegue a triagem silenciosa de chamadas recebidas. | Sim |
| `READ_CONTACTS` | Consulta estritamente **somente leitura** (`ContactsContract.PhoneLookup`) para reconhecer contatos salvos como seguros. | Recomendada |
| `POST_NOTIFICATIONS` | Exibe alertas discretos para chamadas suspeitas ou bloqueadas. | Opcional |
| `INTERNET` | Usada apenas quando a triagem opcional com Gemini IA está ativada. | Opcional |

> **Nunca solicitadas:** Sem `CALL_PHONE`, `WRITE_CONTACTS`, `RECORD_AUDIO`, `READ_CALL_LOG` ou Serviços de Acessibilidade.

---

## Arquitetura

```text
app/src/main/java/com/rachosol/hypershield/
├── HyperShieldApp.kt
├── MainActivity.kt
├── ai/ (AppCheckConfig, GeminiCallRiskClassifier)
├── data/ (local Room DB, preferences DataStore, repository)
├── service/ (HyperCallScreeningService)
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
