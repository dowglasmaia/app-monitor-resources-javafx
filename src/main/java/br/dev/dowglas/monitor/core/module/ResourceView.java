package br.dev.dowglas.monitor.core.module;

import br.dev.dowglas.monitor.core.domain.AlertState;
import br.dev.dowglas.monitor.core.domain.Snapshot;
import br.dev.dowglas.monitor.core.settings.Settings;
import javafx.scene.Node;

/** JavaFX side of a module. All methods run on the FX thread. */
public interface ResourceView {

    /** Value and caption shown inside the shell's resource card (or the footer, for non-card modules). */
    Node cardContent();

    /** Panel shown below the cards when this resource is selected; {@code null} if none. */
    Node detail();

    /** Line chart configuration when selected; {@code null} if none. */
    ChartSpec chart();

    /** Called every tick. Keep it cheap: update texts only. */
    void updateCard(Snapshot snapshot, AlertState alerts, Settings settings);

    /** Called every tick only while the detail panel is visible. */
    void updateDetail(Snapshot snapshot, AlertState alerts, Settings settings);
}
