package br.dev.dowglas.monitor.modules.jvm.ui;

import br.dev.dowglas.monitor.core.domain.AlertState;
import br.dev.dowglas.monitor.core.domain.Metric;
import br.dev.dowglas.monitor.core.domain.ResourceKind;
import br.dev.dowglas.monitor.core.domain.Snapshot;
import br.dev.dowglas.monitor.core.module.ChartSpec;
import br.dev.dowglas.monitor.core.module.ResourceView;
import br.dev.dowglas.monitor.core.settings.Settings;
import br.dev.dowglas.monitor.core.ui.Formatters;
import br.dev.dowglas.monitor.core.ui.Icons;
import br.dev.dowglas.monitor.core.ui.Theme;
import br.dev.dowglas.monitor.modules.jvm.domain.JvmSample;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;

/** Discreet footer line with the Monitor's own JVM numbers. */
public final class JvmStrip implements ResourceView {

    private static final double MB = 1024d * 1024;

    private final Label text = new Label("JVM");
    private final Tooltip tooltip = new Tooltip();
    private final HBox box;
    private final StringBuilder sb = new StringBuilder(96);
    private JvmSample shown;

    public JvmStrip() {
        text.getStyleClass().add("jvm-strip");
        text.setTooltip(tooltip);
        box = new HBox(6, Icons.icon(Icons.COFFEE, Theme.TEXT_2, 13), text);
        box.setAlignment(Pos.CENTER_RIGHT);
    }

    @Override
    public Node cardContent() {
        return box;
    }

    @Override
    public Node detail() {
        return null;
    }

    @Override
    public ChartSpec chart() {
        return null;
    }

    @Override
    public void updateCard(Snapshot snapshot, AlertState alerts, Settings settings) {
        JvmSample s = snapshot.get(ResourceKind.JVM, JvmSample.class);
        if (s == null || s == shown) {
            return; // the probe refreshes every 2 s; skip identical samples
        }
        shown = s;
        sb.setLength(0);
        sb.append("JVM · heap ").append(Formatters.integer(s.heapUsedBytes() / MB));
        if (Metric.isPresent(s.heapMaxBytes())) {
            sb.append('/').append(Formatters.integer(s.heapMaxBytes() / MB));
        }
        sb.append(" MB · GC ").append(s.gcCount()).append(s.gcCount() == 1 ? " coleta/" : " coletas/")
                .append(s.gcMillis()).append(" ms · ").append(s.threads()).append(" threads");
        if (Metric.isPresent(s.processCpuPercent())) {
            sb.append(" · CPU ").append(Formatters.fixed(s.processCpuPercent(), 1)).append('%');
        }
        text.setText(sb.toString());
        tooltip.setText("Coletores: " + s.collectors() + "\nHeap reservado: "
                + Formatters.integer(s.heapCommittedBytes() / MB) + " MB");
    }

    @Override
    public void updateDetail(Snapshot snapshot, AlertState alerts, Settings settings) {
        // footer only
    }
}
