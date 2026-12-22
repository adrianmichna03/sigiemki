package pl.sigiemki;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

/** Przypomnienia. Ustawiony jest zawsze tylko najbliższy alarm, a po nim kolejny. */
public class Reminders extends BroadcastReceiver {
    private static final String CHANNEL = "przypomnienia", RING = "pl.sigiemki.PRZYPOMNIJ", SHOWN = "shown";
    private static final long LATE = 12 * 3_600_000L; // tyle wstecz nadrabiamy, gdy telefon był wyłączony

    /** Alarm, a także włączenie telefonu, zmiana czasu i aktualizacja aplikacji. */
    @Override
    public void onReceive(Context c, Intent i) {
        schedule(c);
        DaysWidget.renderAll(c);
    }

    /** Pokazuje to, na co przyszedł czas, i ustawia następny alarm. Wołać po każdej zmianie wydarzeń. */
    static synchronized void schedule(Context c) {
        AlarmManager m = c.getSystemService(AlarmManager.class);
        PendingIntent ring = PendingIntent.getBroadcast(c, 0, new Intent(c, Reminders.class).setAction(RING),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        m.cancel(ring);
        if (!Data.loggedIn(c)) return;
        long now = System.currentTimeMillis(), from = Math.max(Data.prefs(c).getLong(SHOWN, now), now - LATE);
        List<Plan.Alarm> all = Plan.alarms(Data.events(c));
        for (Plan.Alarm a : all) {
            long at = ms(a.at);
            if (at > now) {
                if (Build.VERSION.SDK_INT < 31 || m.canScheduleExactAlarms()) m.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, ring);
                else m.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, ring);
                break;
            }
            // nie przypominamy o czymś dodanym już po czasie przypomnienia ani o tym, co się zaczęło
            if (at > from && a.event.changed <= at && ms(a.until) > now) show(c, a.event);
        }
        Data.prefs(c).edit().putLong(SHOWN, now).apply();
    }

    private static long ms(LocalDateTime t) {
        return t.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    private static void show(Context c, Plan.Event e) {
        NotificationManager n = c.getSystemService(NotificationManager.class);
        NotificationChannel ch = new NotificationChannel(CHANNEL, "Przypomnienia", NotificationManager.IMPORTANCE_HIGH);
        ch.setDescription("Przypomnienia o wydarzeniach z kalendarza");
        n.createNotificationChannel(ch);
        String text = Plan.when(e, LocalDate.now());
        n.notify(e.id, 1, new Notification.Builder(c, CHANNEL).setSmallIcon(R.drawable.ic_powiadomienie)
                .setColor(c.getColor(R.color.adi)).setContentTitle(e.name()).setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text)).setCategory(Notification.CATEGORY_REMINDER)
                .setAutoCancel(true).setContentIntent(MainActivity.open(c, 1000 + (e.id.hashCode() & 0xffff), e.day)).build());
    }
}
