package pl.sigiemki;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.View;
import android.widget.RemoteViews;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

/** Widget z tygodniem. Strzałki zmieniają tydzień, dotknięcie dnia otwiera jego plan w aplikacji. */
public class WeekWidget extends AppWidgetProvider {
    private static final String PREV = "pl.sigiemki.PREV", NEXT = "pl.sigiemki.NEXT", MIDNIGHT = "pl.sigiemki.POLNOC";
    private static final int LIMIT = 104;

    @Override
    public void onReceive(Context c, Intent i) {
        String a = i.getAction();
        if (PREV.equals(a) || NEXT.equals(a)) {
            int n = Math.max(-LIMIT, Math.min(LIMIT, away(c) + (NEXT.equals(a) ? 1 : -1)));
            Data.prefs(c).edit().putInt("away", n).putString("awayDay", LocalDate.now().toString()).apply();
            renderAll(c);
            refresh(c, 5 * 60_000L);
        } else if (MIDNIGHT.equals(a)) {
            renderAll(c);
            refresh(c, 60_000L);
        } else {
            super.onReceive(c, i);
        }
    }

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        renderAll(c);
        refresh(c, 60_000L);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle options) {
        m.updateAppWidget(id, build(c, options));
    }

    /** Dociąga zmiany z bazy w tle, np. te wpisane przez drugą osobę. */
    private void refresh(Context c, long olderThanMs) {
        PendingResult pending = goAsync();
        new Thread(() -> {
            try {
                if (Data.refresh(c, olderThanMs)) {
                    renderAll(c);
                    Reminders.schedule(c);
                }
            } finally {
                pending.finish();
            }
        }).start();
    }

    /** O ile tygodni przesunięty jest widok. Następnego dnia widget sam wraca do bieżącego tygodnia. */
    private static int away(Context c) {
        SharedPreferences p = Data.prefs(c);
        return LocalDate.now().toString().equals(p.getString("awayDay", "")) ? p.getInt("away", 0) : 0;
    }

    static void renderAll(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] ids = m.getAppWidgetIds(new ComponentName(c, WeekWidget.class));
        if (ids.length == 0) return;
        for (int id : ids) m.updateAppWidget(id, build(c, m.getAppWidgetOptions(id)));
        long midnight = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() + 2000;
        c.getSystemService(AlarmManager.class).set(AlarmManager.RTC, midnight, tap(c, MIDNIGHT));
    }

    private static PendingIntent tap(Context c, String action) {
        return PendingIntent.getBroadcast(c, 0, new Intent(c, WeekWidget.class).setAction(action),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    /** Ile kafelków mieści się w jednym dniu przy tej wysokości widgetu. */
    private static int rows(Bundle options) {
        int height = options == null ? 0 : options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0);
        return height == 0 ? 3 : Math.max(1, Math.min(9, (height - 106) / 23));
    }

    /** Na wąskim widgecie tekst i odstępy są mniejsze, żeby w kafelku zmieściło się „11–22”. */
    private static boolean narrow(Bundle options) {
        int width = options == null ? 0 : options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0);
        return width > 0 && width < 300;
    }

    private static RemoteViews build(Context c, Bundle options) {
        LocalDate today = LocalDate.now(), mon = Plan.monday(today).plusWeeks(away(c));
        boolean in = Data.loggedIn(c);
        List<Plan.Event> all = Data.events(c);
        int rows = rows(options), px = Math.round(c.getResources().getDisplayMetrics().density);
        boolean narrow = narrow(options);
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget);
        v.setTextViewText(R.id.zakres, Plan.week(mon));
        v.setOnClickPendingIntent(R.id.wstecz, tap(c, PREV));
        v.setOnClickPendingIntent(R.id.dalej, tap(c, NEXT));
        v.setOnClickPendingIntent(android.R.id.background, MainActivity.open(c, 99, null));
        v.setViewVisibility(R.id.info, in ? View.GONE : View.VISIBLE);
        v.setViewVisibility(R.id.dni, in ? View.VISIBLE : View.GONE);
        v.removeAllViews(R.id.dni);
        for (int i = 0; i < 7; i++) {
            LocalDate d = mon.plusDays(i);
            boolean now = d.equals(today);
            RemoteViews day = new RemoteViews(c.getPackageName(), R.layout.widget_dzien);
            if (narrow) day.setViewPadding(R.id.dzien, px, 0, px, 0);
            day.setTextViewText(R.id.nazwa, Plan.DNI[i]);
            day.setTextViewText(now ? R.id.numer_dzis : R.id.numer, String.valueOf(d.getDayOfMonth()));
            day.setViewVisibility(R.id.numer_dzis, now ? View.VISIBLE : View.GONE);
            day.setViewVisibility(R.id.numer, now ? View.GONE : View.VISIBLE);
            StringBuilder spoken = new StringBuilder(Plan.full(d));
            List<Plan.Chip> chips = Plan.chips(all, d);
            for (int n = 0; n < chips.size(); n++) {
                Plan.Chip x = chips.get(n);
                spoken.append(", ").append(Plan.person(x.who)).append(' ').append(x.text);
                boolean more = n == rows - 1 && chips.size() > rows;
                if (n < rows) day.addView(R.id.wpisy, chip(c, more ? "" : x.who, more ? "+" + (chips.size() - n) : x.text, narrow));
            }
            day.setContentDescription(R.id.dzien, spoken);
            day.setOnClickPendingIntent(R.id.dzien, MainActivity.open(c, 100 + i, d));
            v.addView(R.id.dni, day);
        }
        return v;
    }

    private static RemoteViews chip(Context c, String who, String text, boolean narrow) {
        int layout = who.equals("adi") ? R.layout.widget_adi : who.equals("san") ? R.layout.widget_san
                : who.equals("raz") ? R.layout.widget_raz : R.layout.widget_reszta;
        RemoteViews v = new RemoteViews(c.getPackageName(), layout);
        v.setTextViewText(R.id.wpis, text);
        if (narrow) v.setTextViewTextSize(R.id.wpis, TypedValue.COMPLEX_UNIT_SP, 10);
        return v;
    }
}
