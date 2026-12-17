package hu.szujo.widgettest;

import android.app.Instrumentation;
import android.app.UiAutomation;
import android.graphics.Rect;
import android.os.Bundle;
import android.os.SystemClock;
import android.util.Log;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.ArrayList;
import java.util.regex.Pattern;

/** Drive the release UI and the system launcher's own confirmation on a clean emulator. */
public final class PinTest extends Instrumentation {
    private static final String TAG = "HUWidgetTest";
    private UiAutomation ui;

    @Override public void onCreate(Bundle args) { super.onCreate(args); start(); }

    @Override public void onStart() {
        Bundle result = new Bundle();
        try {
            ui = getUiAutomation();
            tap(waitFor("Opciók", 30));
            SystemClock.sleep(1200);
            for (int i = 0; i < 6 && find("Widget") == null; i++) {
                touch(0.52f, 0.75f, 0.52f, 0.33f, 16);
                SystemClock.sleep(700);
            }
            tap(waitFor("Widget", 8));
            tap(waitFor("Mini .*", 10));
            AccessibilityNodeInfo add = waitFor("Add( automatically| to (the )?home screen)?|Place automatically", 12);
            if (String.valueOf(add.getPackageName()).startsWith("hu.szujo.")) {
                throw new AssertionError("Expected launcher confirmation");
            }
            Log.i(TAG, "Launcher confirmation: " + add.getPackageName());
            tap(add);
            SystemClock.sleep(3000);
            // The Pixel launcher returns to our activity after confirming. Open Home
            // explicitly, then search the launcher's pages just as a user would.
            if (find("Engedély") == null) {
                AccessibilityNodeInfo home = find("Kezdőképernyő");
                if (home != null) tap(home);
                else ui.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME);
                SystemClock.sleep(2200);
            }
            for (int page = 0; page < 4 && find("Engedély") == null; page++) {
                Log.i(TAG, "Launcher page " + page + " " + visible);
                touch(0.85f, 0.53f, 0.13f, 0.53f, 20);
                SystemClock.sleep(1300);
            }
            AccessibilityNodeInfo widget = waitFor("Engedély", 8);
            Log.i(TAG, "Live home screen widget: " + widget.getPackageName());
            tap(widget);
            waitFor("Opciók|Mini .*|Kezdőképernyő", 15);
            Log.i(TAG, "PASS pin, confirm, see live status, open app");
            result.putString("result", "PASS-PIN");
        } catch (Throwable t) {
            Log.e(TAG, "Pin test failed", t);
            result.putString("failure", t.toString());
        } finally { finish(0, result); }
    }

    private AccessibilityNodeInfo waitFor(String regex, int seconds) {
        long end = SystemClock.uptimeMillis() + seconds * 1000L;
        do {
            AccessibilityNodeInfo node = find(regex);
            if (node != null) return node;
            SystemClock.sleep(350);
        } while (SystemClock.uptimeMillis() < end);
        throw new AssertionError("Expected " + regex + ", saw " + visible);
    }

    private final ArrayList<String> visible = new ArrayList<>();
    private AccessibilityNodeInfo find(String regex) {
        visible.clear();
        return match(ui.getRootInActiveWindow(), Pattern.compile(regex,
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE));
    }

    private AccessibilityNodeInfo match(AccessibilityNodeInfo node, Pattern regex) {
        if (node == null) return null;
        if (node.isVisibleToUser()) {
            for (CharSequence text : new CharSequence[]{node.getText(), node.getContentDescription()}) {
                if (text == null) continue;
                visible.add(text.toString());
                if (regex.matcher(text.toString().trim()).matches()) return node;
            }
        }
        for (int i=0; i<node.getChildCount(); i++) {
            AccessibilityNodeInfo found = match(node.getChild(i), regex);
            if (found != null) return found;
        }
        return null;
    }

    private void tap(AccessibilityNodeInfo node) {
        Rect rect = new Rect();
        node.getBoundsInScreen(rect);
        Log.i(TAG, "Tap " + node.getText() + " " + rect);
        send(rect.centerX(), rect.centerY(), rect.centerX(), rect.centerY(), 1);
        SystemClock.sleep(600);
    }

    private void touch(float x, float y, float toX, float toY, int steps) {
        android.util.DisplayMetrics size = getTargetContext().getResources().getDisplayMetrics();
        send(x * size.widthPixels, y * size.heightPixels, toX * size.widthPixels, toY * size.heightPixels, steps);
    }

    private void send(float x, float y, float toX, float toY, int steps) {
        long start = SystemClock.uptimeMillis();
        for (int i=0; i<=steps; i++) {
            int type = i==0 ? MotionEvent.ACTION_DOWN :
                i==steps ? MotionEvent.ACTION_UP : MotionEvent.ACTION_MOVE;
            MotionEvent event = MotionEvent.obtain(start, SystemClock.uptimeMillis(), type,
                x + (toX-x)*i/steps, y + (toY-y)*i/steps, 0);
            event.setSource(InputDevice.SOURCE_TOUCHSCREEN);
            ui.injectInputEvent(event, true);
            event.recycle();
            SystemClock.sleep(16);
        }
    }
}
