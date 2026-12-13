package app.verity.snowfall;

import android.graphics.Rect;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** In-memory geometry only. No labels, typed text, screenshots or file names are stored. */
final class SnowTargetRegistry {
    static final class Target {
        final String key;
        final Rect bounds;

        Target(String key, Rect bounds) {
            this.key = key;
            this.bounds = new Rect(bounds);
        }
    }

    private static volatile List<Target> targets = Collections.emptyList();

    private SnowTargetRegistry() { }

    static void publish(List<Target> next) {
        ArrayList<Target> safe = new ArrayList<>();
        if (next != null) {
            int count = Math.min(next.size(), 180);
            for (int i = 0; i < count; i++) safe.add(next.get(i));
        }
        targets = Collections.unmodifiableList(safe);
    }

    static List<Target> snapshot() {
        return targets;
    }
}
