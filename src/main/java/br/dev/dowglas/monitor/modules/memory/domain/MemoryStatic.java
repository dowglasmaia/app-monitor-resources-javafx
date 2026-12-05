package br.dev.dowglas.monitor.modules.memory.domain;

/**
 * Memory facts read once. {@code slotsTotal} and {@code formFactor} arrive later from a slow WMI
 * query; until then they are 0 / empty.
 */
public record MemoryStatic(double installedBytes, double speedMTs, int slotsUsed, int slotsTotal, String type, String formFactor) {

    public static final MemoryStatic UNKNOWN = new MemoryStatic(Double.NaN, Double.NaN, 0, 0, "", "");

    public MemoryStatic withSlots(int total, String form) {
        return new MemoryStatic(installedBytes, speedMTs, slotsUsed, total, type, form);
    }
}
