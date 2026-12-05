package br.dev.dowglas.monitor.core.platform;

import oshi.SystemInfo;
import oshi.hardware.HardwareAbstractionLayer;
import oshi.software.os.OperatingSystem;
import oshi.util.GlobalConfig;

/** Single lazily created OSHI entry point (creating {@link SystemInfo} is expensive). */
public final class SystemInfoHolder {

    private volatile SystemInfo systemInfo;
    private volatile HardwareAbstractionLayer hal;
    private volatile OperatingSystem os;

    public SystemInfoHolder() {
        // Match Windows Task Manager CPU % ("Processor Utility" counters).
        GlobalConfig.set(GlobalConfig.OSHI_OS_WINDOWS_CPU_UTILITY, true);
    }

    private SystemInfo info() {
        SystemInfo local = systemInfo;
        if (local == null) {
            synchronized (this) {
                local = systemInfo;
                if (local == null) {
                    local = new SystemInfo();
                    systemInfo = local;
                }
            }
        }
        return local;
    }

    public HardwareAbstractionLayer hardware() {
        HardwareAbstractionLayer local = hal;
        if (local == null) {
            local = info().getHardware();
            hal = local;
        }
        return local;
    }

    public OperatingSystem operatingSystem() {
        OperatingSystem local = os;
        if (local == null) {
            local = info().getOperatingSystem();
            os = local;
        }
        return local;
    }
}
