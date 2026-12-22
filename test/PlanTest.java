package pl.sigiemki;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Testy obliczeń widgetu i przypomnień. Uruchomienie: patrz README. */
class PlanTest {
    private static int id;

    static Plan.Event ev(String d, String dk, String h, String e, String w, String k, String t, int r) {
        return Plan.event("e" + id++, d, dk, h, e, t, w, k, "", "", r, 0);
    }

    static void eq(Object got, Object want) {
        if (!String.valueOf(got).equals(String.valueOf(want))) throw new AssertionError("jest: " + got + ", ma być: " + want);
    }

    static String free(LocalDate d, Plan.Event... e) {
        StringBuilder s = new StringBuilder();
        for (int[] x : Plan.free(Arrays.asList(e), d)) s.append(x[0]).append('-').append(x[1]).append(' ');
        return s.toString().trim();
    }

    static String chips(LocalDate d, Plan.Event... e) {
        List<String> s = new ArrayList<>();
        for (Plan.Chip x : Plan.chips(Arrays.asList(e), d)) s.add(x.who + " " + x.text);
        return s.toString();
    }

    public static void main(String[] a) {
        LocalDate sob = LocalDate.of(2026, 12, 26), nd = sob.plusDays(1), wt = LocalDate.of(2026, 12, 22);
        Plan.Event noc = ev("2026-12-22", "", "20:00", "08:00", "san", "praca", "Praca", 60);
        eq(noc.name(), "Sandra, nocka");
        eq(noc.to(), 1920);
        eq(ev("2026-02-30", "", "", "", "adi", "inne", "x", 60), null);
        eq(ev("2026-12-22", "", "", "", "adi", "egzamin", "Matematyka", 60).name(), "Egzamin: Matematyka");
        eq(ev("2026-12-22", "", "", "", "adi", "egzamin", "Egzamin, fizyka", 60).name(), "Egzamin, fizyka");

        eq(free(wt), "");
        eq(free(sob), "480-1320");
        eq(free(nd, ev("2026-12-27", "", "06:00", "18:00", "san", "praca", "", 60)), "1080-1320");
        eq(free(sob, ev("2026-12-25", "", "20:00", "08:00", "san", "praca", "", 60)), "840-1320");
        eq(free(sob, ev("2026-12-25", "2026-12-27", "", "", "adi", "wyjazd", "Zakopane", 60)), "");
        eq(free(nd, ev("2026-12-25", "2026-12-27", "", "16:00", "adi", "wyjazd", "Zakopane", 60)), "960-1320");

        eq(chips(wt, noc), "[san 20–8]");
        eq(chips(sob), "[raz 8–22]");
        eq(chips(sob, ev("2026-12-26", "", "08:00", "09:30", "adi", "studia", "", 60), ev("2026-12-26", "", "12:00", "13:30", "adi", "studia", "", 60)), "[adi 8–14, raz 14–22]");
        eq(chips(wt, ev("2026-12-22", "", "12:30", "", "san", "inne", "Kurs", 60), ev("2026-12-22", "", "", "", "adi", "inne", "Urlop", 60),
                ev("2026-12-20", "2026-12-23", "", "", "adi", "wyjazd", "Zakopane", 60), ev("2026-12-22", "", "10:00", "", "san", "egzamin", "x", 60)), "[adi Urlop, adi wyjazd, san egz., san 12:30]");
        eq(Plan.week(Plan.monday(wt)), "21–27 grudnia");
        eq(Plan.week(Plan.monday(LocalDate.of(2027, 1, 3))), "28 gru – 3 sty");

        List<Plan.Alarm> al = Plan.alarms(Arrays.asList(noc, ev("2027-02-06", "", "10:00", "", "san", "egzamin", "x", Plan.TYDZIEN_I_DZIEN),
                ev("2026-12-23", "", "", "", "adi", "inne", "x", 60), ev("2026-12-24", "", "10:00", "", "adi", "inne", "bez", -1)));
        StringBuilder s = new StringBuilder();
        for (Plan.Alarm x : al) s.append(x.at).append(' ');
        eq(s.toString().trim(), "2026-12-22T19:00 2026-12-23T08:00 2027-01-30T10:00 2027-02-05T10:00");
        eq(al.get(0).until, LocalDateTime.of(2026, 12, 22, 20, 5));
        eq(al.get(1).until, LocalDateTime.of(2026, 12, 23, 20, 0));

        eq(Plan.when(Plan.event("x", "2026-12-22", "", "20:00", "08:00", "Praca", "san", "praca", "", "Jan K.", 60, 0), wt), "dziś o 20:00, z: Jan K.");
        eq(Plan.when(Plan.event("x", "2026-12-23", "2026-12-24", "06:00", "", "Zakopane", "adi", "wyjazd", "", "", 1440, 0), wt), "Adi, jutro, wyjazd o 6:00");
        eq(Plan.when(Plan.event("x", "2026-12-29", "", "", "", "Kino", "raz", "wyjscie", "Rynek", "", 1440, 0), wt), "Razem, za tydzień, wt 29 grudnia, Rynek");
        System.out.println("widget i przypomnienia ok");
    }
}
