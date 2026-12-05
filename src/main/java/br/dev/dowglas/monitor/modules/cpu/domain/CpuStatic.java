package br.dev.dowglas.monitor.modules.cpu.domain;

/** CPU facts read once at startup. Absent numbers are NaN. */
public record CpuStatic(String name, int physicalCores, int logicalThreads, double baseHz, double l2Bytes, double l3Bytes) {

    public static final CpuStatic UNKNOWN = new CpuStatic("Processador", 0, 0, Double.NaN, Double.NaN, Double.NaN);
}
