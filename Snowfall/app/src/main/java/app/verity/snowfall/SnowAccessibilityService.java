package app.verity.snowfall;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Optional icon-position tracker. It reads only node class/resource-id/bounds.
 * It never reads node text or descriptions and never performs actions.
 */
public final class SnowAccessibilityService extends AccessibilityService {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable poll = new Runnable() {
        @Override public void run() {
            collectVisibleIcons();
            handler.postDelayed(this, 1100L);
        }
    };
    private final Runnable eventCollect = this::collectVisibleIcons;

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        AccessibilityServiceInfo info = getServiceInfo();
        if (info != null) {
            info.eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                    | AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
                    | AccessibilityEvent.TYPE_VIEW_SCROLLED
                    | AccessibilityEvent.TYPE_WINDOWS_CHANGED;
            info.feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC;
            info.flags |= AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS
                    | AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
                    | AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS;
            info.notificationTimeout = 180;
            setServiceInfo(info);
        }
        handler.removeCallbacks(poll);
        handler.post(poll);
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null) return;
        handler.removeCallbacks(eventCollect);
        handler.postDelayed(eventCollect, 100L);
    }

    @Override
    public void onInterrupt() {
        SnowTargetRegistry.publish(new ArrayList<>());
    }

    @Override
    public boolean onUnbind(android.content.Intent intent) {
        handler.removeCallbacks(poll);
        handler.removeCallbacks(eventCollect);
        SnowTargetRegistry.publish(new ArrayList<>());
        return super.onUnbind(intent);
    }

    private void collectVisibleIcons() {
        AccessibilityNodeInfo root = null;
        try {
            root = getRootInActiveWindow();
            if (root == null) {
                SnowTargetRegistry.publish(new ArrayList<>());
                return;
            }

            ArrayList<SnowTargetRegistry.Target> found = new ArrayList<>();
            Set<String> seen = new HashSet<>();
            int[] visited = new int[] { 0 };
            walk(root, found, seen, visited, 0);
            SnowTargetRegistry.publish(found);
        } catch (Throwable ignored) {
            // Some system windows intentionally do not expose an accessibility tree.
        } finally {
            if (root != null) {
                try { root.recycle(); } catch (Throwable ignored) { }
            }
        }
    }

    private void walk(AccessibilityNodeInfo node,
                      List<SnowTargetRegistry.Target> found,
                      Set<String> seen,
                      int[] visited,
                      int depth) {
        if (node == null || depth > 16 || visited[0]++ > 2400 || found.size() >= 180) return;

        try {
            if (node.isVisibleToUser()) {
                CharSequence packageValue = node.getPackageName();
                String packageName = packageValue == null ? "" : packageValue.toString();
                if (!getPackageName().equals(packageName)) {
                    CharSequence classValue = node.getClassName();
                    String className = classValue == null ? "" : classValue.toString();
                    String lower = className.toLowerCase(java.util.Locale.ROOT);
                    boolean iconLike = lower.contains("imageview")
                            || lower.contains("imagebutton")
                            || lower.contains("iconview")
                            || lower.contains("appicon")
                            || lower.endsWith(".icon");
                    if (iconLike) {
                        Rect bounds = new Rect();
                        node.getBoundsInScreen(bounds);
                        float density = getResources().getDisplayMetrics().density;
                        int w = bounds.width();
                        int h = bounds.height();
                        boolean plausibleSize = w >= 16f * density && h >= 16f * density
                                && w <= 180f * density && h <= 180f * density;
                        boolean onScreen = bounds.right > 0 && bounds.bottom > 0
                                && bounds.left < getResources().getDisplayMetrics().widthPixels
                                && bounds.top < getResources().getDisplayMetrics().heightPixels;
                        if (plausibleSize && onScreen) {
                            String viewId = node.getViewIdResourceName();
                            String key = packageName + "|" + className + "|"
                                    + (viewId == null ? "" : viewId) + "|"
                                    + bounds.left + "," + bounds.top + ","
                                    + bounds.right + "," + bounds.bottom;
                            if (seen.add(key)) {
                                found.add(new SnowTargetRegistry.Target(key, bounds));
                            }
                        }
                    }
                }
            }

            int children = Math.min(node.getChildCount(), 80);
            for (int i = 0; i < children && found.size() < 180; i++) {
                AccessibilityNodeInfo child = node.getChild(i);
                if (child != null) {
                    walk(child, found, seen, visited, depth + 1);
                    try { child.recycle(); } catch (Throwable ignored) { }
                }
            }
        } catch (Throwable ignored) {
            // Nodes can disappear while a launcher or file list is being redrawn.
        }
    }
}
