# ADR-003 · OSHI 6.12.0 em vez de 7.x

- Status: aceito
- Data: 05/12/2026

## Contexto

O pedido pede "OSHI 6.x, versão mais recente". Em 05/12/2026 o Maven Central tem a 6.12.0 e
também a linha 7.x.

## Decisão

Usar `com.github.oshi:oshi-core:6.12.0`, a última 6.x, como pedido.

Ajustes feitos sobre o que a OSHI entrega no Windows:

- `GlobalConfig.OSHI_OS_WINDOWS_CPU_UTILITY = true` para o uso de CPU bater com o Gerenciador de
  Tarefas.
- Frequência atual: `getCurrentFreq()` devolve a frequência base constante no Windows. O app lê o
  contador PDH `\Processor Information(_Total)\% Processor Performance` × frequência base
  (`WindowsPdhCounter`, via JNA). Nesta máquina: 3,79 GHz base → ~4,3 GHz atual.
- Cache do sistema (memória "em cache"): `Psapi.GetPerformanceInfo`.
- Slots de memória e formato: consulta WMI única por PowerShell no início.
- Os avisos da OSHI sobre contadores de desempenho desativados no registro são benignos e o
  logger `oshi` fica em `ERROR`.

## Consequências

- Migrar para 7.x depois exige revisar APIs renomeadas; o acesso à OSHI está concentrado nos
  `collector/` de cada módulo e em `SystemInfoHolder`.
