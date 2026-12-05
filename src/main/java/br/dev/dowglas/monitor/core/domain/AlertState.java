package br.dev.dowglas.monitor.core.domain;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/** Active alerts after one evaluation. */
public record AlertState(Set<AlertKind> active) {

    public static final AlertState NONE = new AlertState(EnumSet.noneOf(AlertKind.class));

    public AlertState {
        active = Collections.unmodifiableSet(active.isEmpty() ? EnumSet.noneOf(AlertKind.class) : EnumSet.copyOf(active));
    }

    public int count() {
        return active.size();
    }

    public boolean isEmpty() {
        return active.isEmpty();
    }

    public boolean isActive(AlertKind kind) {
        return active.contains(kind);
    }

    public boolean isAlert(ResourceKind resource) {
        for (AlertKind kind : active) {
            if (kind.resource() == resource) {
                return true;
            }
        }
        return false;
    }

    /** First alert by priority, or {@code null}. */
    public AlertKind primary() {
        return active.isEmpty() ? null : active.iterator().next();
    }

    /** Short pt-BR summary for the header badge. */
    public String headline() {
        if (active.isEmpty()) {
            return "";
        }
        if (active.size() == 1) {
            return primary().message();
        }
        return active.size() + " recursos acima do limite";
    }
}
