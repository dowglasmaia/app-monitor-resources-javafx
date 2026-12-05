# ADR-006 · Janela fixa de 1440×960

- Status: aceito
- Data: 05/12/2026

## Contexto

O usuário pediu "um tamanho único". A skill de referência define uma política responsiva
(1366×850, mínimo 1100×700, faixas de largura); aqui ela foi trocada pelo pedido explícito.

## Decisão

- Cena de 1440×960 px lógicos, janela não redimensionável, centralizada na área útil da tela
  principal (`AppWindow`).
- Se a área útil (já com a escala do Windows aplicada) for mais baixa que 960 + moldura, a altura
  fica limitada a ela e o painel inteiro rola na vertical, sem espremer o layout.
- Só o painel de detalhe rola por dentro quando o conteúdo do recurso não cabe.
- Barra de título escura no Windows 10 20H1+/11 via DWM (`WindowsTitleBar`).

## Consequências

- Layout simples e previsível; `DashboardSnapshotTest` verifica a 1440×960 que nenhum nó sai da
  cena com cada recurso selecionado.
- Em 1920×1080 a 125 % (área útil ~1536×824 lógicos) o app abre com rolagem vertical.
  Verificado de verdade apenas a 100 % num monitor 3440×1440.
