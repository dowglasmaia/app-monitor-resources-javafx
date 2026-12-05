package br.dev.dowglas.monitor.core.platform.lhm;

/** One sensor value reported by LibreHardwareMonitor. */
public record LhmReading(String hardwareType, String hardwareName, String sensorType, String sensorName, double value) {
}
