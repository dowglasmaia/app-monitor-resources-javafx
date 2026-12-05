package br.dev.dowglas.monitor.core.platform;

import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.Structure;
import com.sun.jna.WString;
import com.sun.jna.platform.win32.BaseTSD;
import com.sun.jna.platform.win32.Kernel32;
import com.sun.jna.platform.win32.WinNT;
import com.sun.jna.win32.StdCallLibrary;
import com.sun.jna.win32.W32APIOptions;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Ties external processes (LibreHardwareMonitor bridge, PresentMon, nvidia-smi, typeperf) to the
 * Monitor's lifetime with a Windows Job Object set to kill on close: if the JVM dies for any
 * reason, even killed from the Task Manager, Windows terminates the children. A no-op elsewhere.
 */
public final class ChildProcessJob {

    private static final Logger log = LoggerFactory.getLogger(ChildProcessJob.class);
    private static final int JOB_OBJECT_EXTENDED_LIMIT_INFORMATION = 9;
    private static final int JOB_OBJECT_LIMIT_KILL_ON_JOB_CLOSE = 0x2000;
    private static final int PROCESS_SET_QUOTA = 0x0100;
    private static final int PROCESS_TERMINATE = 0x0001;

    private static final Object LOCK = new Object();
    private static WinNT.HANDLE job;
    private static boolean failed;

    private ChildProcessJob() {
    }

    /** Win32 calls missing from jna-platform. */
    private interface JobApi extends StdCallLibrary {
        JobApi INSTANCE = Native.load("kernel32", JobApi.class, W32APIOptions.DEFAULT_OPTIONS);

        WinNT.HANDLE CreateJobObjectW(Pointer attributes, WString name);

        boolean SetInformationJobObject(WinNT.HANDLE job, int infoClass, Pointer info, int length);

        boolean AssignProcessToJobObject(WinNT.HANDLE job, WinNT.HANDLE process);
    }

    @Structure.FieldOrder({"PerProcessUserTimeLimit", "PerJobUserTimeLimit", "LimitFlags", "MinimumWorkingSetSize",
            "MaximumWorkingSetSize", "ActiveProcessLimit", "Affinity", "PriorityClass", "SchedulingClass",
            "ReadOperationCount", "WriteOperationCount", "OtherOperationCount", "ReadTransferCount",
            "WriteTransferCount", "OtherTransferCount", "ProcessMemoryLimit", "JobMemoryLimit",
            "PeakProcessMemoryUsed", "PeakJobMemoryUsed"})
    public static final class ExtendedLimitInformation extends Structure {
        public long PerProcessUserTimeLimit;
        public long PerJobUserTimeLimit;
        public int LimitFlags;
        public BaseTSD.SIZE_T MinimumWorkingSetSize = new BaseTSD.SIZE_T();
        public BaseTSD.SIZE_T MaximumWorkingSetSize = new BaseTSD.SIZE_T();
        public int ActiveProcessLimit;
        public BaseTSD.ULONG_PTR Affinity = new BaseTSD.ULONG_PTR();
        public int PriorityClass;
        public int SchedulingClass;
        public long ReadOperationCount;
        public long WriteOperationCount;
        public long OtherOperationCount;
        public long ReadTransferCount;
        public long WriteTransferCount;
        public long OtherTransferCount;
        public BaseTSD.SIZE_T ProcessMemoryLimit = new BaseTSD.SIZE_T();
        public BaseTSD.SIZE_T JobMemoryLimit = new BaseTSD.SIZE_T();
        public BaseTSD.SIZE_T PeakProcessMemoryUsed = new BaseTSD.SIZE_T();
        public BaseTSD.SIZE_T PeakJobMemoryUsed = new BaseTSD.SIZE_T();
    }

    /**
     * Puts {@code process} in the Monitor's job. Returns whether it was assigned (always
     * {@code false} outside Windows or if the job could not be created).
     */
    public static boolean assign(Process process) {
        if (!Os.isWindows() || !process.isAlive()) {
            return false;
        }
        try {
            WinNT.HANDLE j = job();
            if (j == null) {
                return false;
            }
            WinNT.HANDLE handle = Kernel32.INSTANCE.OpenProcess(PROCESS_SET_QUOTA | PROCESS_TERMINATE, false, (int) process.pid());
            if (handle == null) {
                return false;
            }
            try {
                return JobApi.INSTANCE.AssignProcessToJobObject(j, handle);
            } finally {
                Kernel32.INSTANCE.CloseHandle(handle);
            }
        } catch (RuntimeException | LinkageError e) {
            log.debug("Não foi possível vincular o processo {} ao job: {}", process.pid(), e.toString());
            return false;
        }
    }

    private static WinNT.HANDLE job() {
        synchronized (LOCK) {
            if (job != null || failed) {
                return job;
            }
            WinNT.HANDLE created = JobApi.INSTANCE.CreateJobObjectW(null, null);
            if (created == null) {
                failed = true;
                log.debug("CreateJobObject falhou: {}", Kernel32.INSTANCE.GetLastError());
                return null;
            }
            ExtendedLimitInformation info = new ExtendedLimitInformation();
            info.LimitFlags = JOB_OBJECT_LIMIT_KILL_ON_JOB_CLOSE;
            info.write();
            if (!JobApi.INSTANCE.SetInformationJobObject(created, JOB_OBJECT_EXTENDED_LIMIT_INFORMATION,
                    info.getPointer(), info.size())) {
                failed = true;
                log.debug("SetInformationJobObject falhou: {}", Kernel32.INSTANCE.GetLastError());
                Kernel32.INSTANCE.CloseHandle(created);
                return null;
            }
            job = created; // kept open for the JVM's lifetime; Windows closes it when the process ends
            return job;
        }
    }
}
