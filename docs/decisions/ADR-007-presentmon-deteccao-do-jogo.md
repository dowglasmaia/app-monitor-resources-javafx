# ADR-007 · FPS com PresentMon e detecção do jogo

- Status: aceito
- Data: 05/12/2026

## Contexto

FPS de jogos no Windows vem de eventos ETW de apresentação de quadros. O PresentMon (MIT, Intel)
faz isso por linha de comando e funciona sem administrador para processos do próprio usuário.

## Decisão

- Um `PresentMon.exe` de longa duração com `--output_stdout --v2_metrics --no_track_input
  --no_track_display --no_track_gpu`, sessão `MonitorDeRecursos` e exclusões (dwm, explorer,
  navegadores). A saída vem em UTF-16 LE com BOM quando redirecionada; `LineStreamProcess` detecta.
- `PresentMonCsvParser` lê as colunas pelo nome do cabeçalho (1.x: `MsBetweenPresents`,
  `TimeInSeconds`; 2.x: `FrameTime`, `CPUStartTime`).
- **As taxas usam o relógio do próprio PresentMon** (`CPUStartTime`), não a hora de chegada das
  linhas: o stdout chega em lotes e a medida por chegada dava 67 fps para um processo a 120 fps.
- **Jogo = processo em primeiro plano** com pelo menos 10 fps. Ao trocar para outra janela (o
  próprio Monitor, por exemplo), o último processo que se qualificou em primeiro plano continua
  selecionado enquanto apresentar quadros. Apps de desktop que animam em segundo plano e nunca
  estiveram na frente são ignorados (antes da correção, um app Electron a 120 fps em segundo
  plano aparecia como "jogo").
- `FrameStats`: FPS médio, 1% low (média dos 1 % piores frametimes), frametime recente.
- Gargalo (heurística): GPU ≥ 95 % → "GPU"; thread de CPU mais carregada ≥ 90 % → "CPU".

## Consequências

- Se o Monitor abrir com o jogo já em segundo plano, o jogo aparece quando ganhar foco uma vez.
- Processos de outra conta aparecem como `<unknown>` sem administrador e são ignorados; se o
  PresentMon falhar por permissão, o painel explica como habilitar.
