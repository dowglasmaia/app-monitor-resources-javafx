# ADR-004 · Sensores de GPU e temperatura via LibreHardwareMonitor num processo PowerShell

- Status: aceito
- Data: 05/12/2026

## Contexto

A máquina de referência tem AMD Radeon RX 6600 e Ryzen 7 5700G. A OSHI não dá uso, VRAM,
temperatura nem consumo da GPU, e a temperatura de CPU no Windows depende de driver.
`nvidia-smi` só serve para NVIDIA. O LibreHardwareMonitor (MPL-2.0) lê AMD, NVIDIA e Intel, mas é
uma biblioteca .NET.

## Decisão

`core.platform.lhm.LhmBridge` inicia um PowerShell 5.1 de longa duração que roda
`lhm-bridge.ps1` (extraído para `~/.monitor-recursos/bin`). O script carrega
`LibreHardwareMonitorLib.dll` (net472, de `third-party/lhm`), abre CPU e GPU e imprime uma linha
JSON por segundo. O Java lê em uma thread virtual, guarda o último quadro e o descarta após 5 s.
O processo termina sozinho se o pai sumir (`-ParentPid`) e é encerrado com `destroy` +
`destroyForcibly` em 2 s no fechamento. Reinício com backoff de 1 a 30 s; desiste após 5 falhas
rápidas.

A GPU usa a cadeia `CompositeGpuProvider`: LibreHardwareMonitor → `nvidia-smi` em fluxo →
`typeperf` (contadores "GPU Engine" e "GPU Adapter Memory") → nada ("—"). Campos são fundidos
por prioridade; a próxima fonte só inicia se a anterior não der dados em 10 s ou morrer.

## Verificado nesta máquina (sem administrador)

- GPU AMD: uso, VRAM usada/total, temperatura e consumo — funcionam.
- CPU Ryzen: temperatura, clocks e consumo vêm 0 sem administrador → tratados como ausentes ("—").

## Consequências

- Sem DLL nativa nem JNI .NET no processo Java; uma falha do LHM não derruba o app.
- Custo: um `powershell.exe` residente, fora da JVM: **91 MB de working set** medido nesta
  máquina com a DLL carregada e CPU+GPU abertos (ADR-005). É o maior consumidor de memória
  depois da própria JVM; preso ao Monitor por um Job Object (morre junto se a JVM for morta).
- Temperatura da CPU exige executar como administrador; o app não instala driver.
- A ponte carrega as DLLs com `Assembly.UnsafeLoadFrom`, não `LoadFrom`: quem baixa o zip e extrai
  pelo Explorer recebe os arquivos marcados como vindos da internet (`Zone.Identifier`), e o .NET
  Framework recusa `LoadFrom` neles (`0x80131515`), o que deixava o app sem GPU e temperaturas. As
  DLLs vêm do próprio pacote e têm o SHA-256 conferido no build. O teste de fumaça do CI reproduz
  esse cenário e exige o primeiro quadro do LHM no log ("Primeiro quadro do LibreHardwareMonitor").
