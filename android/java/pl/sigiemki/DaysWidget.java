package pl.sigiemki;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.util.SizeF;
import android.view.Gravity;
import android.view.View;
import android.widget.RemoteViews;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Widget: duża data, plan na dziś oraz mniejsze jutro i pojutrze. Dotknięcie dnia otwiera jego plan w aplikacji. */
public class DaysWidget extends AppWidgetProvider {
    private static final String MIDNIGHT = "pl.sigiemki.POLNOC";
    private static final String[] KIEDY = {"dziś", "jutro", "pojutrze"};
    private static final int[] CYFRY = {R.drawable.c_0, R.drawable.c_1, R.drawable.c_2, R.drawable.c_3, R.drawable.c_4,
            R.drawable.c_5, R.drawable.c_6, R.drawable.c_7, R.drawable.c_8, R.drawable.c_9};
    private static final int[] RZEDY = {Gravity.TOP, Gravity.CENTER_VERTICAL, Gravity.BOTTOM};

    @Override
    public void onReceive(Context c, Intent i) {
        if (MIDNIGHT.equals(i.getAction())) update(c);
        else super.onReceive(c, i);
    }

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        update(c);
    }

    private void update(Context c) {
        renderAll(c);
        PendingResult pending = goAsync();
        new Thread(() -> { // zmiany z bazy, np. wpisane przez drugą osobę, gdy aplikacja jest zamknięta
            try {
                if (Data.refresh(c, 60_000L)) {
                    renderAll(c);
                    Reminders.schedule(c);
                }
            } finally {
                pending.finish();
            }
        }).start();
    }

    static void renderAll(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] ids = m.getAppWidgetIds(new ComponentName(c, DaysWidget.class));
        if (ids.length == 0) return;
        m.updateAppWidget(ids, build(c));
        PendingIntent next = PendingIntent.getBroadcast(c, 0, new Intent(c, DaysWidget.class).setAction(MIDNIGHT),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        long midnight = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() + 2000;
        c.getSystemService(AlarmManager.class).set(AlarmManager.RTC, midnight, next);
    }

    private static RemoteViews build(Context c) {
        LocalDateTime now = LocalDateTime.now();
        if (!Data.loggedIn(c)) {
            RemoteViews v = frame(c, R.layout.widget, now.toLocalDate());
            v.setViewVisibility(R.id.dni, View.GONE);
            v.setViewVisibility(R.id.info, View.VISIBLE);
            return v;
        }
        List<Plan.Event> all = Data.events(c);
        List<List<Plan.Entry>> days = new ArrayList<>();
        for (int i = 0; i < 3; i++) days.add(Plan.entries(all, now.toLocalDate().plusDays(i), now));
        if (Build.VERSION.SDK_INT < 31) return spread(c, now.toLocalDate(), days, false);
        // Android sam wybiera największy układ, który mieści się w rozmiarze ustawionym przez użytkownika.
        Map<SizeF, RemoteViews> sizes = new HashMap<>();
        sizes.put(new SizeF(200, 40), scroll(c, now.toLocalDate(), days));
        sizes.put(new SizeF(200, height(days, false)), spread(c, now.toLocalDate(), days, false));
        sizes.put(new SizeF(200, height(days, true) + 50), spread(c, now.toLocalDate(), days, true));
        return new RemoteViews(sizes);
    }

    /** Wysokość potrzebna na wszystkie wpisy w dp, według wymiarów z res/layout/widget_*.xml. */
    private static int height(List<List<Plan.Entry>> days, boolean allBig) {
        int h = 17 + 49 * Math.max(1, days.get(0).size());
        for (List<Plan.Entry> d : days.subList(1, 3)) h += 19 + (allBig ? 49 : 27) * d.size();
        return h;
    }

    /** Ramka z dużą dzisiejszą datą. */
    private static RemoteViews frame(Context c, int layout, LocalDate today) {
        RemoteViews v = new RemoteViews(c.getPackageName(), layout);
        int n = today.getDayOfMonth();
        v.setTextViewText(R.id.dzien_tygodnia, Plan.weekday(today));
        v.setTextViewText(R.id.miesiac, Plan.MIESIACE[today.getMonthValue() - 1]);
        v.setViewVisibility(R.id.cyfra1, n < 10 ? View.GONE : View.VISIBLE);
        v.setImageViewResource(R.id.cyfra1, CYFRY[n / 10]);
        v.setImageViewResource(R.id.cyfra2, CYFRY[n % 10]);
        v.setOnClickPendingIntent(android.R.id.background, MainActivity.open(c, 99, null));
        return v;
    }

    private static RemoteViews spread(Context c, LocalDate today, List<List<Plan.Entry>> days, boolean allBig) {
        RemoteViews v = frame(c, R.layout.widget, today);
        v.setViewVisibility(R.id.dni, View.VISIBLE);
        v.setViewVisibility(R.id.info, View.GONE);
        v.removeAllViews(R.id.dni);
        for (int i = 0; i < 3; i++) {
            RemoteViews day = day(c, today, i, days.get(i), i == 0 || allBig);
            day.setInt(R.id.dzien, "setGravity", RZEDY[i]);
            // lista wystaje 3 dp w dół na odstęp pod ostatnim wpisem, a pusty dzień go nie ma
            int gap = i == 2 && days.get(2).isEmpty() ? Math.round(3 * c.getResources().getDisplayMetrics().density) : 0;
            day.setViewPadding(R.id.dzien, 0, 0, 0, gap);
            day.setOnClickPendingIntent(R.id.dzien, MainActivity.open(c, 100 + i, today.plusDays(i)));
            v.addView(R.id.dni, day);
        }
        return v;
    }

    private static RemoteViews scroll(Context c, LocalDate today, List<List<Plan.Entry>> days) {
        RemoteViews v = frame(c, R.layout.widget_lista, today);
        RemoteViews.RemoteCollectionItems.Builder items = new RemoteViews.RemoteCollectionItems.Builder().setHasStableIds(true);
        for (int i = 0; i < 3; i++) {
            RemoteViews day = day(c, today, i, days.get(i), i == 0);
            day.setOnClickFillInIntent(R.id.dzien, new Intent().putExtra(MainActivity.DAY, today.plusDays(i).toString()));
            items.addItem(i, day);
        }
        v.setPendingIntentTemplate(R.id.dni, MainActivity.openAny(c));
        v.setRemoteAdapter(R.id.dni, items.build());
        return v;
    }

    private static RemoteViews day(Context c, LocalDate today, int i, List<Plan.Entry> entries, boolean big) {
        LocalDate d = today.plusDays(i);
        String nothing = entries.isEmpty() ? ", nic w planach" : "";
        StringBuilder spoken = new StringBuilder(KIEDY[i] + ", " + Plan.full(d) + nothing);
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_dzien);
        v.setViewVisibility(R.id.podpis, i == 0 ? View.GONE : View.VISIBLE);
        v.setTextViewText(R.id.kiedy, KIEDY[i]);
        v.setTextViewText(R.id.data, Plan.shortDate(d) + nothing);
        v.removeAllViews(R.id.wpisy);
        for (Plan.Entry e : entries) {
            v.addView(R.id.wpisy, entry(c, e, big));
            spoken.append(". ").append(e.title).append(", ").append(e.more);
        }
        if (i == 0 && entries.isEmpty()) v.addView(R.id.wpisy, new RemoteViews(c.getPackageName(), R.layout.widget_pusto));
        v.setContentDescription(R.id.dzien, spoken);
        return v;
    }

    private static RemoteViews entry(Context c, Plan.Entry e, boolean big) {
        int color = e.who.equals("adi") ? R.color.adi : e.who.equals("san") ? R.color.san : R.color.raz;
        RemoteViews v = new RemoteViews(c.getPackageName(), big ? R.layout.widget_duzy : R.layout.widget_maly);
        v.setImageViewResource(R.id.ikona, icon(e.icon));
        if (Build.VERSION.SDK_INT >= 31) v.setColorStateList(R.id.ikona, "setImageTintList", color);
        else v.setInt(R.id.ikona, "setColorFilter", c.getColor(color));
        v.setTextViewText(R.id.tytul, e.title);
        v.setTextViewText(R.id.opis, big ? e.more : e.time);
        return v;
    }

    private static int icon(String name) {
        switch (name) {
            case "noc": return R.drawable.i_noc;
            case "dzien": return R.drawable.i_dzien;
            case "popoludnie": return R.drawable.i_popoludnie;
            case "studia": return R.drawable.i_studia;
            case "egzamin": return R.drawable.i_egzamin;
            case "zdrowie": return R.drawable.i_zdrowie;
            case "wyjscie": return R.drawable.i_wyjscie;
            case "wyjazd": return R.drawable.i_wyjazd;
            case "urodziny": return R.drawable.i_urodziny;
            case "razem": return R.drawable.i_razem;
            default: return R.drawable.i_inne;
        }
    }
}
