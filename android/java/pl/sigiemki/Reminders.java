package pl.sigiemki;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.os.Build;
import android.service.notification.StatusBarNotification;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/** Przypomnienia: zwykłe powiadomienie, a przy ważnych wydarzeniach dodatkowo budzik. Ustawiony jest zawsze tylko najbliższy alarm, a po nim kolejny. */
public class Reminders extends BroadcastReceiver {
    private static final String CHANNEL = "przypomnienia", LOUD = "wazne", OFF = "pl.sigiemki.WYLACZ", RING = "pl.sigiemki.PRZYPOMNIJ", SHOWN = "shown";
    private static final long LATE = 12 * 3_600_000L; // tyle wstecz nadrabiamy, gdy telefon był wyłączony

    static final String ID = "id";
    static final long RINGING = 120_000L; // tyle dzwoni budzik, gdy nikt go nie wyłączy

    /** Alarm, a także włączenie telefonu, zmiana czasu i aktualizacja aplikacji. */
    @Override
    public void onReceive(Context c, Intent i) {
        if (OFF.equals(i.getAction())) {
            silence(c, i.getStringExtra(ID));
            return;
        }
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
        List<Plan.Alarm> all = Plan.alarms(Data.events(c)), due = new ArrayList<>();
        for (Plan.Alarm a : all) {
            long at = ms(a.at);
            if (at > now) {
                if (Build.VERSION.SDK_INT < 31 || m.canScheduleExactAlarms()) m.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, ring);
                else m.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, ring);
                break;
            }
            // nie przypominamy o czymś dodanym już po czasie przypomnienia ani o tym, co się zaczęło
            if (at > from && a.event.changed <= at && ms(a.until) > now) due.add(a);
        }
        for (Plan.Alarm a : due) if (a.loud) show(c, a.event, true); // najpierw budziki, inne nie mogą ich zagłuszyć
        for (Plan.Alarm a : due) if (!a.loud) show(c, a.event, false);
        Data.prefs(c).edit().putLong(SHOWN, now).apply();
    }

    private static long ms(LocalDateTime t) {
        return t.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    private static void show(Context c, Plan.Event e, boolean loud) {
        NotificationManager n = c.getSystemService(NotificationManager.class);
        NotificationChannel ch = new NotificationChannel(CHANNEL, "Przypomnienia", NotificationManager.IMPORTANCE_HIGH);
        ch.setDescription("Przypomnienia o wydarzeniach z kalendarza");
        n.createNotificationChannel(ch);
        String text = Plan.when(e, LocalDate.now());
        Notification.Builder b = new Notification.Builder(c, CHANNEL).setSmallIcon(R.drawable.ic_powiadomienie)
                .setColor(c.getColor(R.color.adi)).setContentTitle(e.name()).setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text)).setCategory(Notification.CATEGORY_REMINDER)
                .setAutoCancel(true).setContentIntent(MainActivity.open(c, 1000 + (e.id.hashCode() & 0xffff), e.day));
        if (loud) { // to zostaje na liście, gdy budzik ucichnie, a dzwoni tylko budzik
            b.setGroup(LOUD).setGroupAlertBehavior(Notification.GROUP_ALERT_SUMMARY);
            alarm(c, n, e, text);
        }
        n.notify(e.id, 1, b.build());
    }

    /** Dzwoni i wibruje dźwiękiem budzika, także przy wyciszonym telefonie, a na zablokowanym pokazuje cały ekran. */
    private static void alarm(Context c, NotificationManager n, Plan.Event e, String text) {
        NotificationChannel ch = new NotificationChannel(LOUD, "Ważne wydarzenia", NotificationManager.IMPORTANCE_HIGH);
        ch.setDescription("Dzwonią jak budzik, aż je wyłączysz");
        ch.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM), new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
        ch.enableVibration(true);
        ch.setVibrationPattern(new long[] {0, 700, 400, 700, 400, 700, 1000});
        ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        n.createNotificationChannel(ch);
        // Własna grupa z nagłówkiem. Bez niej Android 16 dokleja budzik do innych powiadomień i go wycisza.
        n.notify(LOUD, 3, new Notification.Builder(c, LOUD).setSmallIcon(R.drawable.ic_powiadomienie).setColor(0xFFC22B2B)
                .setContentTitle("Ważne wydarzenia").setGroup(LOUD).setGroupSummary(true)
                .setGroupAlertBehavior(Notification.GROUP_ALERT_CHILDREN).setAutoCancel(true).build());
        int code = 100_000 + (e.id.hashCode() & 0xffff), flags = PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT;
        PendingIntent off = PendingIntent.getBroadcast(c, code, new Intent(c, Reminders.class).setAction(OFF).putExtra(ID, e.id), flags);
        PendingIntent screen = PendingIntent.getActivity(c, code, new Intent(c, AlarmActivity.class).putExtra(ID, e.id)
                .putExtra("title", e.name()).putExtra("text", text).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), flags);
        Notification a = new Notification.Builder(c, LOUD).setSmallIcon(R.drawable.ic_powiadomienie).setColor(0xFFC22B2B)
                .setContentTitle("Ważne: " + e.name()).setContentText(text).setStyle(new Notification.BigTextStyle().bigText(text))
                .setGroup(LOUD).setCategory(Notification.CATEGORY_ALARM).setVisibility(Notification.VISIBILITY_PUBLIC).setOngoing(true)
                .setTimeoutAfter(RINGING).setContentIntent(screen).setFullScreenIntent(screen, true)
                .addAction(new Notification.Action.Builder(null, "Wyłącz", off).build()).build();
        a.flags |= Notification.FLAG_INSISTENT;
        n.notify(e.id, 2, a);
    }

    /** Wyłącza budzik i sprząta powiadomienie, bo zostało już zauważone. */
    static void silence(Context c, String id) {
        NotificationManager n = c.getSystemService(NotificationManager.class);
        n.cancel(id, 2);
        n.cancel(id, 1);
        for (StatusBarNotification x : n.getActiveNotifications()) {
            if (LOUD.equals(x.getNotification().getGroup()) && x.getId() != 3 && !id.equals(x.getTag())) return;
        }
        n.cancel(LOUD, 3); // sam nagłówek nie ma już po co wisieć
    }
}
