package pl.sigiemki.host;

import android.app.Activity;
import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;

/** Ekran tylko do testów: pokazuje widget Sigiemek w kilku rozmiarach, tak jak robi to ekran główny telefonu. */
public class Host extends Activity {
    private static final int[][] DP = {{370, 128}, {370, 190}, {250, 160}, {370, 280}};
    private AppWidgetHost host;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        float dp = getResources().getDisplayMetrics().density;
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setBackgroundColor(0xFF6E8B9A);
        box.setPadding(0, Math.round(36 * dp), 0, 0);
        setContentView(box);
        AppWidgetManager m = AppWidgetManager.getInstance(this);
        new AppWidgetHost(this, 7).deleteHost();
        host = new AppWidgetHost(this, 7);
        for (int[] s : DP) {
            int id = host.allocateAppWidgetId();
            Bundle o = new Bundle();
            o.putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, s[0]);
            o.putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, s[0]);
            o.putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, s[1]);
            o.putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, s[1]);
            if (!m.bindAppWidgetIdIfAllowed(id, new ComponentName("pl.sigiemki", "pl.sigiemki.WeekWidget"), o)) {
                throw new IllegalStateException("Brak zgody na widget (appwidget grantbind)");
            }
            View v = host.createView(getApplicationContext(), id, m.getAppWidgetInfo(id));
            v.setPadding(0, 0, 0, 0);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Math.round(s[0] * dp), Math.round(s[1] * dp));
            p.topMargin = Math.round(12 * dp);
            box.addView(v, p);
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        host.startListening();
    }

    @Override
    protected void onStop() {
        host.stopListening();
        super.onStop();
    }
}
