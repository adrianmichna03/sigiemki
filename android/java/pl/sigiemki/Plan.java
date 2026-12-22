package pl.sigiemki;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** Obliczenia dla widgetu i przypomnień, bez Androida. Zasady te same co w web/logic.js, testy: test/PlanTest.java. */
final class Plan {
    private static final String[] DNI = {"pon", "wt", "śr", "czw", "pt", "sob", "nd"}, DNI_TYGODNIA = {"poniedziałek", "wtorek",
            "środa", "czwartek", "piątek", "sobota", "niedziela"};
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
        final boolean important;

        private Event(String id, LocalDate day, LocalDate last, LocalTime start, LocalTime end, String title,
                String who, String kind, String place, String people, int remind, long changed, boolean important) {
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
            this.important = important;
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

        /** Nazwa rysunku w widgecie. */
        String icon() {
            return !kind.equals("praca") ? kind : start == null || from() < 720 ? "dzien" : from() >= 1080 ? "noc" : "popoludnie";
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
            String p, String z, int r, long ch, boolean a) {
        LocalDate day = date(d), last = date(dk);
        if (day == null) return null;
        if (!k.equals("wyjazd") || last == null || last.isBefore(day)) last = day;
        return new Event(id, day, last, time(h), time(e), t, w, k, p, z, r, ch, a);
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

    /** Jeden wpis w widgecie: time to krótki dopisek, more pełny. */
    static final class Entry {
        final String who, icon, title, time, more;
        final int at;

        Entry(String who, String icon, String title, String time, String more, int at) {
            this.who = who;
            this.icon = icon;
            this.title = title;
            this.time = time;
            this.more = more;
            this.at = at;
        }

        Entry(Event e, String time, int at) {
            this(e.who, e.icon(), e.name(), time, (e.kind.equals("praca") ? "" : person(e.who) + ", ")
                    + (time.isEmpty() ? "cały dzień" : time) + (e.place.isEmpty() ? "" : ", " + e.place)
                    + (e.people.isEmpty() ? "" : ", z: " + e.people), at);
        }
    }

    /** Wpisy jednego dnia: wspólny wolny czas, potem wydarzenia po kolei. Kilka zajęć jednej osoby to jeden wpis. */
    static List<Entry> entries(List<Event> all, LocalDate d, LocalDateTime now) {
        List<Entry> out = new ArrayList<>();
        Map<String, List<Event>> classes = new TreeMap<>();
        for (Event e : all) {
            if (e.timed() && e.day.equals(d.minusDays(1)) && d.equals(now.toLocalDate()) && e.to() > 1440 + minute(now.toLocalTime())) {
                out.add(new Entry(e, "trwa do " + hm(e.to()), -1)); // zaczęło się wczoraj, np. nocka
            } else if (e.covers(d) && e.timed() && e.kind.equals("studia")) {
                classes.computeIfAbsent(e.who, w -> new ArrayList<>()).add(e);
            } else if (e.covers(d)) {
                out.add(new Entry(e, hours(e, d), e.timed() ? e.from() : -1));
            }
        }
        for (List<Event> x : classes.values()) {
            x.sort(Comparator.comparingInt(Event::from));
            Event first = x.get(0);
            int end = 0;
            Set<String> names = new LinkedHashSet<>(); // sam przedmiot, bez „, wykład”
            for (Event e : x) {
                end = Math.max(end, e.to());
                names.add(e.title.split(",")[0]);
            }
            String time = hm(first.from()) + "–" + hm(end);
            out.add(x.size() == 1 ? new Entry(first, hours(first, d), first.from()) : new Entry(first.who, "studia",
                    person(first.who) + ", zajęcia", time, time + ", " + String.join(", ", names), first.from()));
        }
        out.sort(Comparator.comparingInt((Entry x) -> x.at));
        List<int[]> free = free(all, d);
        if (!free.isEmpty()) out.add(0, new Entry("raz", "razem", together(free), "wolne", "wspólny wolny czas", -1));
        return out;
    }

    private static String hours(Event e, LocalDate d) {
        if (e.trip()) {
            if (e.day.equals(d)) return e.start == null ? "wyjazd" : "wyjazd " + hm(minute(e.start));
            return !e.last.equals(d) ? "wyjazd" : e.end == null ? "powrót" : "powrót " + hm(minute(e.end));
        }
        return e.start == null ? "" : hm(e.from()) + (e.end == null ? "" : "–" + hm(e.to()));
    }

    private static String together(List<int[]> free) {
        if (free.get(0)[0] == OD && free.get(0)[1] == DO) return "Cały dzień razem";
        StringBuilder s = new StringBuilder();
        for (int[] x : free) {
            s.append(s.length() == 0 ? "Razem " : " i ").append(x[1] == DO ? "od " + hm(x[0]) : hm(x[0]) + "–" + hm(x[1]));
        }
        return s.toString();
    }

    static String weekday(LocalDate d) {
        return DNI_TYGODNIA[d.getDayOfWeek().getValue() - 1];
    }

    static String shortDate(LocalDate d) {
        return DNI[d.getDayOfWeek().getValue() - 1] + " " + d.getDayOfMonth();
    }

    static String full(LocalDate d) {
        return shortDate(d) + " " + MIESIACE[d.getMonthValue() - 1];
    }

    /** Jedno przypomnienie: kiedy je pokazać i do kiedy ma sens. */
    static final class Alarm {
        final LocalDateTime at, until;
        final Event event;
        /** Ma dzwonić jak budzik: ważne wydarzenie najwyżej dobę przed początkiem. */
        final boolean loud;

        Alarm(LocalDateTime at, LocalDateTime until, Event event, boolean loud) {
            this.at = at;
            this.until = until;
            this.event = event;
            this.loud = loud;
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
            for (int m : before) out.add(new Alarm(s.minusMinutes(m), until, e, e.important && m <= 1440));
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
