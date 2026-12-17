package hu.szujo.widgettest;

import android.app.Instrumentation;
import android.appwidget.*;
import android.content.*;
import android.os.*;
import android.util.Log;
import android.view.*;
import android.widget.*;
import java.util.*;

/** Isolated emulator-only host. No app resources, classes or permissions are shared. */
public final class WidgetHostTest extends Instrumentation {
    private String app = "hu.szujo.hucallblocker";
    private static final String TAG = "HUWidgetTest";
    private AppWidgetHost host;
    private AppWidgetManager manager;
    private Context context;
    private int id;
    private AppWidgetHostView view;
    private volatile boolean ready;
    private volatile Throwable failure;

    @Override public void onCreate(Bundle args) {
        super.onCreate(args);
        if (args != null && "yes".equals(args.getString("trial"))) app += ".widgetcheck";
        start();
    }

    @Override public void onStart() {
        Bundle result = new Bundle();
        try {
            context = getTargetContext();
            manager = AppWidgetManager.getInstance(context);
            main(() -> { host = new AppWidgetHost(context, 413) {
                @Override protected AppWidgetHostView onCreateView(Context c, int widgetId, AppWidgetProviderInfo info) {
                    return new AppWidgetHostView(c) {
                        @Override public void updateAppWidget(RemoteViews incoming) {
                            Log.i(TAG, "Host received " + (incoming == null ? "initial view" : "live RemoteViews"));
                            super.updateAppWidget(incoming);
                        }
                    };
                }
            };
            host.startListening(); });
            List<AppWidgetProviderInfo> widgets = manager.getInstalledProvidersForPackage(
                app, android.os.Process.myUserHandle());
            if (widgets.size() != 4) throw new AssertionError("Providers: " + widgets.size());
            for (AppWidgetProviderInfo info : widgets) verify(info);
            result.putString("result", "PASS-ALL-FOUR");
        } catch (Throwable t) {
            Log.e(TAG, "Failed", t);
            result.putString("failure", t.toString());
        } finally {
            if (host != null) { host.stopListening(); host.deleteHost(); }
            finish(0, result);
        }
    }

    private void main(Runnable task) {
        runOnMainSync(() -> { try { task.run(); } catch (Throwable t) { failure = t; } });
        if (failure != null) throw new AssertionError(failure);
    }

    private void verify(AppWidgetProviderInfo info) {
        String name = info.provider.getClassName();
        int expected = name.endsWith("MiniProtectionWidget") ? 0 :
            name.endsWith("DetailedProtectionWidget") ? 3 : 2;
        main(() -> {
            // Validate initialLayout separately, before the receiver sends any data.
            View initial = new RemoteViews(app, info.initialLayout).apply(context, new FrameLayout(context));
            if (initial == null) throw new AssertionError(name);
            id = host.allocateAppWidgetId();
            if (!manager.bindAppWidgetIdIfAllowed(id, info.provider))
                throw new AssertionError("bind refused: " + name);
            view = host.createView(context, id, info);
        });
        waitForWidget(name, expected);
        main(() -> {
            Bundle options = new Bundle();
            options.putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 240);
            options.putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 360);
            options.putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 64);
            options.putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 160);
            manager.updateAppWidgetOptions(id, options);
        });
        SystemClock.sleep(500);
        main(() -> { host.stopListening(); host.startListening(); view = host.createView(context, id, info); });
        waitForWidget(name, expected);
        main(() -> host.deleteAppWidgetId(id));
        Log.i(TAG, "PASS " + app + " " + name + " initial, bind, update, reattach");
    }

    private void waitForWidget(String name, int expected) {
        ready = false;
        ArrayList<String> labels = new ArrayList<>();
        long start = SystemClock.elapsedRealtime();
        for (int attempt = 0; attempt < 240 && !ready; attempt++) {
            SystemClock.sleep(150);
            main(() -> {
                labels.clear();
                int w = Math.round(context.getResources().getDisplayMetrics().density *
                    (expected == 0 ? 72 : name.contains("Compact") ? 160 : 300));
                int h = Math.round(context.getResources().getDisplayMetrics().density *
                    (expected == 3 ? 180 : name.endsWith(".ProtectionWidget") ? 120 : 70));
                view.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
                view.layout(0, 0, w, h);
                read(view, labels);
                int zeros = Collections.frequency(labels, "0");
                ready = labels.stream().anyMatch(s -> s.startsWith("Engedély") || s.contains("aktív")
                    || s.equals("Aktív")) && zeros == expected && labels.contains("[image]");
            });
        }
        Log.i(TAG, "Waited " + (SystemClock.elapsedRealtime() - start) + " ms: " + labels);
        if (!ready) throw new AssertionError(name + " failed to render: " + labels);
    }

    private void read(View child, List<String> labels) {
        if (child instanceof TextView) labels.add(((TextView) child).getText().toString());
        if (child instanceof ImageView && ((ImageView) child).getDrawable() != null) labels.add("[image]");
        if (child instanceof ViewGroup) {
            ViewGroup group = (ViewGroup)child;
            for (int i=0; i<group.getChildCount(); i++) read(group.getChildAt(i), labels);
        }
    }
}
