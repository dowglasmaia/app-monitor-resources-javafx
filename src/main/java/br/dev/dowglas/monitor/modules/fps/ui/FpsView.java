package br.dev.dowglas.monitor.modules.fps.ui;

import br.dev.dowglas.monitor.core.domain.AlertState;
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
import br.dev.dowglas.monitor.modules.fps.FpsModule;
import br.dev.dowglas.monitor.modules.fps.domain.FpsSample;
import javafx.scene.Node;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.List;

public final class FpsView implements ResourceView {

    private final CardValue card = new CardValue("FPS");
    private final PanelHeader header = new PanelHeader(Icons.GAMEPAD, Theme.GPU);
    private final Stat now = new Stat("FPS atual");
    private final Stat average = new Stat("Média");
    private final Stat low = new Stat("1% low");
    private final Stat frameTime = new Stat("Frametime");
    private final Stat bottleneck = new Stat("Gargalo");
    private final VBox detail;
    private final ChartSpec chart = new ChartSpec(
            "Jogo · FPS",
            List.of(new ChartSpec.Line(FpsModule.SERIES_FPS, "FPS", Theme.GPU, true)),
            Double.NaN, "",
            null,
            snap -> {
                FpsSample s = snap.get(ResourceKind.FPS, FpsSample.class);
                return s == null || !s.active() ? Formatters.ABSENT : Formatters.integer(s.fpsNow());
            },
            "FPS");

    public FpsView() {
        detail = new VBox(18, header, new HBox(36, now, average, low, frameTime, bottleneck));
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
        FpsSample s = snapshot.get(ResourceKind.FPS, FpsSample.class);
        if (s == null || !s.active()) {
            card.setValue(Formatters.ABSENT);
            card.setCaption(s == null || s.status() == FpsSample.Status.NO_GAME ? "Nenhum jogo" : shortStatus(s.status()));
            return;
        }
        card.setValue(Formatters.integer(s.fpsNow()));
        card.setCaption("1% low " + Formatters.integer(s.onePercentLow()));
    }

    private static String shortStatus(FpsSample.Status status) {
        return switch (status) {
            case STARTING -> "Iniciando…";
            case NEEDS_ADMIN -> "Requer administrador";
            case UNAVAILABLE -> "Indisponível";
            default -> "Nenhum jogo";
        };
    }

    @Override
    public void updateDetail(Snapshot snapshot, AlertState alerts, Settings settings) {
        FpsSample s = snapshot.get(ResourceKind.FPS, FpsSample.class);
        if (s == null || !s.active()) {
            FpsSample.Status status = s == null ? FpsSample.Status.UNAVAILABLE : s.status();
            header.setTitle(status.message());
            header.setSubtitle(switch (status) {
                case NO_GAME, STARTING -> "Abra um jogo (DirectX, Vulkan ou OpenGL) e deixe-o em primeiro plano por um instante";
                case NEEDS_ADMIN -> "O PresentMon precisa de administrador ou do grupo \"Usuários de log de desempenho\"";
                default -> "PresentMon não encontrado ou sistema sem suporte";
            });
            for (Stat stat : new Stat[] {now, average, low, frameTime, bottleneck}) {
                stat.setValue(Formatters.ABSENT);
            }
            return;
        }
        header.setTitle(s.game());
        String sub = s.api().isEmpty() ? "" : s.api() + " · ";
        header.setSubtitle(sub + "sessão de " + Formatters.duration(s.sessionSeconds()));
        now.setValue(Formatters.integer(s.fpsNow()));
        average.setValue(Formatters.integer(s.fpsAverage()));
        low.setValue(Formatters.integer(s.onePercentLow()));
        frameTime.setValue(Formatters.fixed(s.frameTimeMs(), 1) + " ms");
        String b = FpsSample.bottleneck(snapshot.percent(ResourceKind.GPU), snapshot.peakLoad(ResourceKind.CPU));
        bottleneck.setValue(b.isEmpty() ? Formatters.ABSENT : b);
    }
}
