package br.dev.dowglas.monitor.modules.fps.collector;

/**
 * Parses PresentMon CSV rows by header name, so it works with 1.x ({@code MsBetweenPresents},
 * {@code TimeInSeconds}) and 2.x ({@code FrameTime}, {@code CPUStartTime}) metrics. Stateful: the
 * first header line defines the columns.
 */
public final class PresentMonCsvParser {

    /**
     * One presented frame.
     *
     * @param timeMs when the frame started on PresentMon's own clock (ms since capture start), or
     *               NaN if the CSV has no time column; rates are measured on this clock because
     *               stdout lines arrive in batches
     */
    public record Frame(String application, int processId, String runtime, double frameTimeMs, double timeMs) {

        public Frame(String application, int processId, String runtime, double frameTimeMs) {
            this(application, processId, runtime, frameTimeMs, Double.NaN);
        }
    }

    private int app = -1;
    private int pid = -1;
    private int runtime = -1;
    private int frameTime = -1;
    private int time = -1;
    private double timeScale = 1;
    private int width;

    public boolean hasHeader() {
        return app >= 0 && pid >= 0 && frameTime >= 0;
    }

    /** Returns a frame for data rows, {@code null} for the header or unusable rows. */
    public Frame accept(String line) {
        String[] cells = line.split(",", -1);
        if (cells.length > 1 && cells[0].equals("Application")) {
            readHeader(cells);
            return null;
        }
        if (!hasHeader() || cells.length < width) {
            return null;
        }
        String application = cells[app];
        if (application.isEmpty() || application.equals("<unknown>")) {
            return null;
        }
        try {
            int processId = Integer.parseInt(cells[pid]);
            double ft = Double.parseDouble(cells[frameTime]);
            if (!(ft > 0) || ft > 5_000) {
                return null;
            }
            double t = time >= 0 ? Double.parseDouble(cells[time]) * timeScale : Double.NaN;
            return new Frame(application, processId, runtime >= 0 ? cells[runtime] : "", ft, t);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private void readHeader(String[] cells) {
        app = pid = runtime = frameTime = time = -1;
        for (int i = 0; i < cells.length; i++) {
            switch (cells[i]) {
                case "Application" -> app = i;
                case "ProcessID" -> pid = i;
                case "PresentRuntime", "Runtime" -> runtime = i;
                case "FrameTime", "MsBetweenPresents" -> {
                    if (frameTime < 0) {
                        frameTime = i;
                    }
                }
                case "CPUStartTime" -> {
                    time = i;
                    timeScale = 1;
                }
                case "TimeInSeconds" -> {
                    if (time < 0) {
                        time = i;
                        timeScale = 1000;
                    }
                }
                default -> { }
            }
        }
        width = Math.max(Math.max(Math.max(app, pid), Math.max(runtime, frameTime)), time) + 1;
    }
}
