package br.dev.dowglas.monitor.modules.disk.domain;

/** A mounted volume ("C:" / "Sistema" / "Samsung SSD 980 PRO"). */
public record VolumeInfo(String mount, String label, String model, double usedBytes, double totalBytes) {

    public double usedPercent() {
        return totalBytes > 0 ? Math.max(0, Math.min(100, usedBytes * 100 / totalBytes)) : Double.NaN;
    }

    /** "C: Sistema" or "C: Disco local" when the volume has no label. */
    public String title() {
        return mount + " " + (label == null || label.isBlank() ? "Disco local" : label);
    }
}
