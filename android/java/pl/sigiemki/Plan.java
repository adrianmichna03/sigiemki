package pl.sigiemki;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Obliczenia dla widgetu i przypomnień, bez Androida. Zasady te same co w web/logic.js, testy: test/PlanTest.java. */
final class Plan {
    static final String[] DNI = {"pon", "wt", "śr", "czw", "pt", "sob", "nd"};
    static final String[] MIESIACE = {"stycznia", "lutego", "marca", "kwietnia", "maja", "czerwca",
            "lipca", "sierpnia", "września", "października", "listopada", "grudnia"};
    /** Przypomnienie „tydzień i dzień wcześniej”. */
    static final int TYDZIEN_I_DZIEN = 11520;
    private static final int OD = 480, DO = 1320, NAJMNIEJ = 120, SEN = 840;

    private Plan() {}

    static final class Event {
        final String id, title, who, kind, place, people;
        final LocalDate day, last;
        final LocalTime start, end;
        final int remind;
        final long changed;

        private Event(String id, LocalDate day, LocalDate last, LocalTime start, LocalTime end, String title,
                String who, String kind, String place, String people, int remind, long changed) {
            this.id = id;
            this.day = day;
            this.last = last;
            this.start = start;
            this.end = end;
            this.title = title;
            this.who = who;
            this.kind = kind;
            this.place = place;
            this.people = people;
            this.remind = remind;
            this.changed = changed;
        }

        boolean trip() {
            return kind.equals("wyjazd");
        }

        /** Ma godzinę i zajmuje konkretny czas (wyjazd zajmuje całe dni). */
        boolean timed() {
            return start != null && !trip();
        }

        int from() {
            return minute(start);
        }

        /** Koniec w minutach od północy dnia wydarzenia: nocka kończy się po 1440, bez końca = godzina. */
        int to() {
            if (end == null) return from() + 60;
            int b = minute(end);
            return b <= from() ? b + 1440 : b;
        }

        boolean covers(LocalDate d) {
            return !d.isBefore(day) && !d.isAfter(last);
        }

        String name() {
            if (kind.equals("praca")) {
                String shift = start == null ? "praca" : from() >= 1080 ? "nocka" : from() < 720 ? "dniówka" : "popołudnie";
                return person(who) + ", " + shift;
            }
            String t = title.toLowerCase(Locale.ROOT);
            boolean named = t.contains("egzamin") || t.contains("zalicz") || t.contains("kolokw");
            return kind.equals("egzamin") && !named ? "Egzamin: " + title : title;
        }
    }

    /** Wydarzenie z danych aplikacji albo null, gdy data jest niepoprawna. */
    static Event event(String id, String d, String dk, String h, String e, String t, String w, String k,
            String p, String z, int r, long ch) {
        LocalDate day = date(d), last = date(dk);
        if (day == null) return null;
        if (!k.equals("wyjazd") || last == null || last.isBefore(day)) last = day;
        return new Event(id, day, last, time(h), time(e), t, w, k, p, z, r, ch);
    }

    private static LocalDate date(String s) {
        try {
            return s == null || s.isEmpty() ? null : LocalDate.parse(s);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private static LocalTime time(String s) {
        try {
            return s == null || s.isEmpty() ? null : LocalTime.parse(s);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private static int minute(LocalTime t) {
        return t.getHour() * 60 + t.getMinute();
    }

    static String hm(int m) {
        int x = m % 1440;
        return x / 60 + ":" + (x % 60 < 10 ? "0" : "") + x % 60;
    }

    static String person(String who) {
        return who.equals("adi") ? "Adi" : who.equals("san") ? "Sandra" : "Razem";
    }

    /** Wspólny wolny czas: sobota i niedziela 8–22, okna od 2 godzin, po nocce Sandra śpi do 14. */
    static List<int[]> free(List<Event> all, LocalDate d) {
        List<int[]> out = new ArrayList<>(), busy = new ArrayList<>();
        if (d.getDayOfWeek().getValue() < 6) return out;
        for (Event e : all) {
            if (e.trip()) {
                if (!e.covers(d)) continue;
                busy.add(new int[] {e.day.equals(d) && e.start != null ? minute(e.start) : 0,
                        e.last.equals(d) && e.end != null ? minute(e.end) : 1440});
            } else if (e.start != null && e.day.equals(d)) {
                busy.add(new int[] {e.from(), e.to()});
            } else if (e.start != null && e.day.equals(d.minusDays(1)) && e.to() > 1440) {
                int b = e.to() - 1440;
                boolean night = e.who.equals("san") && e.kind.equals("praca") && b > 180;
                busy.add(new int[] {0, night ? Math.max(b, SEN) : b});
            }
        }
        busy.sort(Comparator.comparingInt((int[] x) -> x[0]));
        int at = OD;
        for (int[] x : busy) {
            int a = Math.min(x[0], DO);
            if (a - at >= NAJMNIEJ) out.add(new int[] {at, a});
            at = Math.max(at, x[1]);
        }
        if (DO - at >= NAJMNIEJ) out.add(new int[] {at, DO});
        return out;
    }

    /** Jeden kafelek w dniu widgetu. */
    static final class Chip {
        final String who, text;
        final int at;

        Chip(String who, String text, int at) {
            this.who = who;
            this.text = text;
            this.at = at;
        }
    }

    static List<Chip> chips(List<Event> all, LocalDate d) {
        List<Chip> out = new ArrayList<>();
        for (String w : new String[] {"adi", "san", "raz"}) { // zajęcia jednej osoby w jednym kafelku
            int a = Integer.MAX_VALUE, b = 0;
            for (Event e : all) {
                if (!e.kind.equals("studia") || !e.who.equals(w) || !e.timed() || !e.day.equals(d)) continue;
                a = Math.min(a, e.from());
                b = Math.max(b, e.to());
            }
            if (b > 0) out.add(new Chip(w, a / 60 + "–" + (b + 59) / 60 % 24, a));
        }
        for (Event e : all) {
            if (!e.covers(d) || e.kind.equals("studia") && e.timed()) continue;
            String text;
            if (e.trip()) text = "wyjazd";
            else if (e.kind.equals("egzamin")) text = "egz.";
            else if (e.start == null) text = e.title;
            else if (e.end != null && e.from() % 60 == 0 && e.to() % 60 == 0) text = e.from() / 60 + "–" + e.to() / 60 % 24;
            else text = hm(e.from());
            out.add(new Chip(e.who, text, e.timed() ? e.from() : -1));
        }
        int[] best = null; // z wolnych okien tylko najdłuższe, żeby zmieściło się w widgecie
        for (int[] f : free(all, d)) if (best == null || f[1] - f[0] >= best[1] - best[0]) best = f;
        if (best != null) out.add(new Chip("raz", (best[0] + 59) / 60 + "–" + best[1] / 60, best[0]));
        out.sort(Comparator.comparingInt((Chip x) -> x.at));
        return out;
    }

    static LocalDate monday(LocalDate d) {
        return d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    static String week(LocalDate mon) {
        LocalDate sun = mon.plusDays(6);
        String a = MIESIACE[mon.getMonthValue() - 1], b = MIESIACE[sun.getMonthValue() - 1];
        return a.equals(b) ? mon.getDayOfMonth() + "–" + sun.getDayOfMonth() + " " + b
                : mon.getDayOfMonth() + " " + a.substring(0, 3) + " – " + sun.getDayOfMonth() + " " + b.substring(0, 3);
    }

    static String full(LocalDate d) {
        return DNI[d.getDayOfWeek().getValue() - 1] + " " + d.getDayOfMonth() + " " + MIESIACE[d.getMonthValue() - 1];
    }

    /** Jedno przypomnienie: kiedy je pokazać i do kiedy ma sens. */
    static final class Alarm {
        final LocalDateTime at, until;
        final Event event;

        Alarm(LocalDateTime at, LocalDateTime until, Event event) {
            this.at = at;
            this.until = until;
            this.event = event;
        }
    }

    /** Wszystkie przypomnienia po kolei. Wydarzenie bez godziny liczy się od 9:00. */
    static List<Alarm> alarms(List<Event> all) {
        List<Alarm> out = new ArrayList<>();
        for (Event e : all) {
            if (e.remind < 0) continue;
            LocalDateTime s = e.start != null ? e.day.atTime(e.start) : e.day.atTime(9, 0);
            LocalDateTime until = e.start != null ? s.plusMinutes(5) : e.day.atTime(20, 0);
            int[] before = e.remind == TYDZIEN_I_DZIEN ? new int[] {10080, 1440} : new int[] {e.remind};
            for (int m : before) out.add(new Alarm(s.minusMinutes(m), until, e));
        }
        out.sort(Comparator.comparing((Alarm a) -> a.at));
        return out;
    }

    /** Treść przypomnienia, np. „dziś o 20:00, z: Jan K.” */
    static String when(Event e, LocalDate today) {
        long n = ChronoUnit.DAYS.between(today, e.day);
        String s = n == 0 ? "dziś" : n == 1 ? "jutro" : n == 7 ? "za tydzień, " + full(e.day) : full(e.day);
        if (e.start != null) s += (e.trip() ? ", wyjazd o " : " o ") + hm(minute(e.start));
        if (!e.kind.equals("praca")) s = person(e.who) + ", " + s;
        if (!e.place.isEmpty()) s += ", " + e.place;
        if (!e.people.isEmpty()) s += ", z: " + e.people;
        return s;
    }
}
