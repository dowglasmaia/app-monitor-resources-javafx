package br.dev.dowglas.monitor.modules.gpu.ui;

import br.dev.dowglas.monitor.core.domain.AlertKind;
import br.dev.dowglas.monitor.core.domain.AlertState;
import br.dev.dowglas.monitor.core.domain.Metric;
import br.dev.dowglas.monitor.core.domain.ResourceKind;
import br.dev.dowglas.monitor.core.domain.Snapshot;
import br.dev.dowglas.monitor.core.module.ChartSpec;
import br.dev.dowglas.monitor.core.module.ResourceView;
import br.dev.dowglas.monitor.core.settings.Settings;
import br.dev.dowglas.monitor.core.ui.CardValue;
import br.dev.dowglas.monitor.core.ui.Formatters;
import br.dev.dowglas.monitor.core.ui.Icons;
import br.dev.dowglas.monitor.core.ui.PanelHeader;
import br.dev.dowglas.monitor.core.ui.Stat;
import br.dev.dowglas.monitor.core.ui.Theme;
import br.dev.dowglas.monitor.modules.gpu.GpuModule;
import br.dev.dowglas.monitor.modules.gpu.domain.GpuReading;
import br.dev.dowglas.monitor.modules.gpu.domain.GpuSample;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.List;

public final class GpuView implements ResourceView {

    private static final double GB = 1024d * 1024 * 1024;

    private final CardValue card = new CardValue("%");
    private final PanelHeader header = new PanelHeader(Icons.GPU, Theme.GPU);
    private final Stat usage = new Stat("Uso");
    private final Stat vram = new Stat("VRAM");
    private final Stat temperature = new Stat("Temperatura");
    private final Stat power = new Stat("Consumo");
    private final Label source = new Label();
    private final VBox detail;
    private final ChartSpec chart = new ChartSpec(
            "GPU · uso e VRAM",
            List.of(new ChartSpec.Line(GpuModule.SERIES_USAGE, "GPU", Theme.GPU, true),
                    new ChartSpec.Line(GpuModule.SERIES_VRAM, "VRAM", Theme.SECONDARY_SERIES, false)),
            100, "%",
            s -> s.limits().gpu(),
            snap -> Formatters.integer(snap.percent(ResourceKind.GPU)),
            "%");

    public GpuView() {
        usage.setAccent(true);
        source.getStyleClass().add("legend-note");
        detail = new VBox(18, header, new HBox(36, usage, vram, temperature, power), source);
        detail.getStyleClass().add("detail-body");
    }

    @Override
    public Node cardContent() {
        return card;
    }

    @Override
    public Node detail() {
        return detail;
    }

    @Override
    public ChartSpec chart() {
        return chart;
    }

    @Override
    public void updateCard(Snapshot snapshot, AlertState alerts, Settings settings) {
        GpuSample s = snapshot.get(ResourceKind.GPU, GpuSample.class);
        if (s == null) {
            card.setValue(Formatters.ABSENT);
            return;
        }
        GpuReading r = s.reading();
        boolean alert = alerts.isAlert(ResourceKind.GPU);
        card.setValue(Formatters.integer(r.usagePercent()));
        String temp = Metric.isPresent(r.temperatureC()) ? Formatters.celsius(r.temperatureC()) : "";
        String caption;
        if (alert) {
            caption = alerts.isActive(AlertKind.GPU_TEMPERATURE) && !alerts.isActive(AlertKind.GPU_USAGE)
                    ? "Temperatura alta" : "Acima do limite";
            caption += temp.isEmpty() ? "" : " · " + temp;
        } else {
            caption = Metric.isPresent(r.vramUsedBytes()) ? "VRAM " + Formatters.fixed(r.vramUsedBytes() / GB, 1) + " GB" : "";
            if (!temp.isEmpty()) {
                caption = caption.isEmpty() ? temp : caption + " · " + temp;
            }
        }
        card.setCaption(caption);
        card.setAlert(alert);
    }

    @Override
    public void updateDetail(Snapshot snapshot, AlertState alerts, Settings settings) {
        GpuSample s = snapshot.get(ResourceKind.GPU, GpuSample.class);
        if (s == null) {
            return;
        }
        GpuReading r = s.reading();
        header.setTitle(s.info().name());
        String sub = Metric.isPresent(s.vramTotalBytes()) ? Formatters.integer(s.vramTotalBytes() / GB) + " GB de VRAM" : "";
        if (!s.info().driver().isEmpty()) {
            sub += (sub.isEmpty() ? "" : " · ") + "driver " + s.info().driver();
        }
        header.setSubtitle(sub);
        usage.setValue(Formatters.integer(r.usagePercent()) + "%");
        usage.setAlert(alerts.isActive(AlertKind.GPU_USAGE));
        vram.setValue(Metric.isPresent(r.vramUsedBytes()) && Metric.isPresent(s.vramTotalBytes())
                ? Formatters.fixed(r.vramUsedBytes() / GB, 1) + " de " + Formatters.integer(s.vramTotalBytes() / GB) + " GB"
                : Formatters.ABSENT);
        temperature.setValue(Formatters.celsius(r.temperatureC()));
        temperature.setAlert(alerts.isActive(AlertKind.GPU_TEMPERATURE));
        power.setValue(Formatters.watts(r.powerW()));
        source.setText(s.source().isEmpty()
                ? "Sem fonte de sensores da GPU no momento"
                : "Fonte: " + s.source());
    }
}
