# ADR-001 · Sem Spring: composição manual no `AppContext`

- Status: aceito
- Data: 05/12/2026
- Autor: Dowglas Maia — Engenheiro de Software

## Contexto

O pedido fixa "sem frameworks pesados de DI; injeção manual no `Main`/`AppContext`". O app tem
uma tela, sete módulos e cerca de dez serviços de vida longa. A skill de referência usada para
o esqueleto (JavaFX + Spring Boot) sobe um contexto Spring em `Application.init()`.

## Decisão

Não usar Spring nem outro contêiner. `app.AppContext` é a raiz de composição: cria
`SettingsService`, `LhmBridge`, o `ModuleRegistry` com os sete módulos, as sondas, o
`HistoryStore`, o `DashboardViewModel` e o `SamplingService`, liga os ouvintes e fecha tudo na
ordem inversa em `close()`. É a única classe que conhece todos os módulos.

Mantido da skill: `main` numa classe que não estende `Application` (`Launcher`), serviços
criados em `init()` fora da FX thread, encerramento em `stop()`.

## Consequências

- Partida mais rápida e menos memória: nada de varredura de classpath, proxies ou reflexão.
  Medido: serviços prontos em ~0,3 s (ver README, "Leveza").
- Dependências explícitas no construtor; os testes montam as peças sem contêiner.
- Novas dependências entre serviços são ligadas à mão em um único lugar.
