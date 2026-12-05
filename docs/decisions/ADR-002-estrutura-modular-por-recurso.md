# ADR-002 · Estrutura modular por recurso

- Status: aceito
- Data: 05/12/2026

## Contexto

O pedido sugeria camadas globais (`domain`, `collector`, `ui`…). Na revisão do plano foi pedida
"uma estrutura modular, mas organizada". Cada recurso (CPU, memória, disco, rede, GPU, jogo, JVM)
tem domínio, coleta e tela próprios, que mudam juntos.

## Decisão

Um único projeto Maven, com módulos de pacote:

- `core`: o que é comum (domínio genérico `Snapshot`/`ResourceSample`/`RingBuffer`/alertas,
  contrato de módulo, amostragem, configurações, plataforma, componentes de UI e gráficos).
- `modules/<recurso>`: `XxxModule` (contrato) + `domain/` + `collector/` + `ui/`.
- `shell`: monta a tela única a partir dos módulos registrados.
- `app`: ciclo de vida JavaFX e composição.

Contrato (`core.module.ResourceModule`): `kind()`, `showsCard()`, `createProbe(ProbeContext)`
(real ou demonstração), `historySeries()`, `createView(ViewContext)`.

As regras são verificadas por `ModuleBoundaryTest` (varre os `import` dos fontes):
domínios sem JavaFX/OSHI/Jackson/JNA; `core` não conhece `modules`/`shell`/`app`; um módulo não
importa outro; `collector` e `ui` de um módulo não se importam; coleta sem JavaFX.

## Consequências

- Adicionar um recurso = criar `modules/<novo>` e registrar uma linha no `AppContext`.
- O compartilhado sobe para `core` (ex.: `LhmBridge`, usado por CPU e GPU).
- Módulos Maven separados ou JPMS não foram adotados: um jar só é mais simples de empacotar e o
  teste de fronteiras já impede o acoplamento.
