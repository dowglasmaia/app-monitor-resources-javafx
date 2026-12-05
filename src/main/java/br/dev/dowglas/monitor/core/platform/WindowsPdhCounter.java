package br.dev.dowglas.monitor.core.platform;

import br.dev.dowglas.monitor.core.domain.Metric;
import com.sun.jna.Library;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.Structure;
import com.sun.jna.platform.win32.Pdh;
import com.sun.jna.platform.win32.WinNT.HANDLEByReference;
import com.sun.jna.ptr.IntByReference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * One Windows performance counter read through PDH (English counter path, so it works on
 * localized Windows). Rate counters need two collections: the first {@link #read()} returns absent.
 * Not thread-safe; used from the sampler thread only. The native buffer is reused across reads.
 */
public final class WindowsPdhCounter implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(WindowsPdhCounter.class);
    private static final int PDH_FMT_DOUBLE = 0x00000200;
    private static final int PDH_FMT_NOCAP100 = 0x00008000;

    @Structure.FieldOrder({"cStatus", "doubleValue"})
    public static final class FormattedValue extends Structure {
        public int cStatus;
        public double doubleValue;
    }

    private interface PdhFormatted extends Library {
        PdhFormatted INSTANCE = Native.load("pdh", PdhFormatted.class);

        int PdhGetFormattedCounterValue(Pointer counter, int format, IntByReference type, FormattedValue value);
    }

    private final String path;
    private final HANDLEByReference query = new HANDLEByReference();
    private final HANDLEByReference counter = new HANDLEByReference();
    private final FormattedValue value = new FormattedValue();
    private boolean open;

    private WindowsPdhCounter(String path) {
        this.path = path;
    }

    /** Opens the counter, or returns {@code null} when unavailable (not Windows, counter missing). */
    public static WindowsPdhCounter open(String englishPath) {
        if (!Os.isWindows()) {
            return null;
        }
        WindowsPdhCounter c = new WindowsPdhCounter(englishPath);
        try {
            Pdh pdh = Pdh.INSTANCE;
            if (pdh.PdhOpenQuery(null, null, c.query) != 0) {
                return null;
            }
            c.open = true;
            if (pdh.PdhAddEnglishCounter(c.query.getValue(), englishPath, null, c.counter) != 0) {
                c.close();
                return null;
            }
            pdh.PdhCollectQueryData(c.query.getValue());
            return c;
        } catch (LinkageError | RuntimeException e) {
            log.debug("Contador {} indisponível: {}", englishPath, e.toString());
            c.close();
            return null;
        }
    }

    /** Collects and returns the current value, or absent. */
    public double read() {
        if (!open) {
            return Metric.ABSENT;
        }
        if (Pdh.INSTANCE.PdhCollectQueryData(query.getValue()) != 0) {
            return Metric.ABSENT;
        }
        int r = PdhFormatted.INSTANCE.PdhGetFormattedCounterValue(
                counter.getValue().getPointer(), PDH_FMT_DOUBLE | PDH_FMT_NOCAP100, null, value);
        return r == 0 && value.cStatus == 0 ? value.doubleValue : Metric.ABSENT;
    }

    public String path() {
        return path;
    }

    @Override
    public void close() {
        if (open) {
            Pdh.INSTANCE.PdhCloseQuery(query.getValue());
            open = false;
        }
    }
}
