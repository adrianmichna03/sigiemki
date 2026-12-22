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
        return Plan.event("e" + id++, d, dk, h, e, t, w, k, "", "", r, 0, false);
    }

    static void eq(Object got, Object want) {
        if (!String.valueOf(got).equals(String.valueOf(want))) throw new AssertionError("jest: " + got + ", ma być: " + want);
    }

    static String free(LocalDate d, Plan.Event... e) {
        StringBuilder s = new StringBuilder();
        for (int[] x : Plan.free(Arrays.asList(e), d)) s.append(x[0]).append('-').append(x[1]).append(' ');
        return s.toString().trim();
    }

    /** Wpisy widgetu: osoba, rysunek, tytuł / krótki dopisek / pełny dopisek. */
    static String entries(LocalDate d, String now, Plan.Event... e) {
        List<String> s = new ArrayList<>();
        for (Plan.Entry x : Plan.entries(Arrays.asList(e), d, LocalDateTime.parse(now))) {
            s.add(x.who + " " + x.icon + " " + x.title + " / " + x.time + " / " + x.more);
        }
        return String.join("\n", s);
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

        String dzis = "2026-12-22T12:00";
        Plan.Event nocka = Plan.event("n", "2026-12-22", "", "20:00", "08:00", "Praca", "san", "praca", "", "Jan K.", 60, 0, false);
        eq(entries(wt, dzis), "");
        eq(entries(wt, dzis, nocka), "san noc Sandra, nocka / 20:00–8:00 / 20:00–8:00, z: Jan K.");
        eq(entries(wt.plusDays(1), dzis, nocka), "");
        eq(entries(wt.plusDays(1), "2026-12-23T07:59", nocka), "san noc Sandra, nocka / trwa do 8:00 / trwa do 8:00, z: Jan K.");
        eq(entries(wt.plusDays(1), "2026-12-23T08:00", nocka), "");
        eq(entries(sob, dzis), "raz razem Cały dzień razem / wolne / wspólny wolny czas");
        eq(entries(sob, dzis, ev("2026-12-26", "", "12:00", "13:30", "adi", "studia", "SAP, projekt", 60),
                ev("2026-12-26", "", "18:15", "19:45", "san", "studia", "Patologia, wykład", 60), ev("2026-12-26", "", "10:30", "11:15", "adi", "studia", "SAP, wykład", 60)),
                "raz razem Razem 8:00–10:30 i 13:30–18:15 i od 19:45 / wolne / wspólny wolny czas\n"
                + "adi studia Adi, zajęcia / 10:30–13:30 / 10:30–13:30, SAP\nsan studia Patologia, wykład / 18:15–19:45 / Sandra, 18:15–19:45");
        eq(entries(wt, dzis, ev("2026-12-22", "", "12:30", "", "san", "inne", "Kurs", 60), ev("2026-12-22", "", "", "", "adi", "inne", "Urlop", 60),
                ev("2026-12-22", "", "14:00", "20:00", "san", "praca", "Praca", 60), ev("2026-12-22", "", "10:00", "", "san", "egzamin", "Chemia", 60)),
                "adi inne Urlop /  / Adi, cały dzień\nsan egzamin Egzamin: Chemia / 10:00 / Sandra, 10:00\n"
                + "san inne Kurs / 12:30 / Sandra, 12:30\nsan popoludnie Sandra, popołudnie / 14:00–20:00 / 14:00–20:00");
        Plan.Event trip = ev("2026-12-21", "2026-12-23", "09:00", "18:30", "raz", "wyjazd", "Zakopane", 60);
        eq(entries(wt.minusDays(1), dzis, trip), "raz wyjazd Zakopane / wyjazd 9:00 / Razem, wyjazd 9:00");
        eq(entries(wt, dzis, trip), "raz wyjazd Zakopane / wyjazd / Razem, wyjazd");
        eq(entries(wt.plusDays(1), dzis, trip), "raz wyjazd Zakopane / powrót 18:30 / Razem, powrót 18:30");
        eq(Plan.weekday(wt) + ", " + Plan.shortDate(wt) + ", " + Plan.full(wt), "wtorek, wt 22, wt 22 grudnia");

        List<Plan.Alarm> al = Plan.alarms(Arrays.asList(noc, ev("2027-02-06", "", "10:00", "", "san", "egzamin", "x", Plan.TYDZIEN_I_DZIEN),
                ev("2026-12-23", "", "", "", "adi", "inne", "x", 60), ev("2026-12-24", "", "10:00", "", "adi", "inne", "bez", -1)));
        StringBuilder s = new StringBuilder();
        for (Plan.Alarm x : al) s.append(x.at).append(' ');
        eq(s.toString().trim(), "2026-12-22T19:00 2026-12-23T08:00 2027-01-30T10:00 2027-02-05T10:00");
        List<Plan.Alarm> wazne = Plan.alarms(Arrays.asList(Plan.event("w", "2027-02-06", "", "10:00", "", "x", "san", "egzamin", "", "", Plan.TYDZIEN_I_DZIEN, 0, true)));
        eq(wazne.get(0).loud + " " + wazne.get(1).loud + " " + al.get(0).loud, "false true false"); // tydzień wcześniej jeszcze cicho
        eq(al.get(0).until, LocalDateTime.of(2026, 12, 22, 20, 5));
        eq(al.get(1).until, LocalDateTime.of(2026, 12, 23, 20, 0));

        eq(Plan.when(Plan.event("x", "2026-12-22", "", "20:00", "08:00", "Praca", "san", "praca", "", "Jan K.", 60, 0, false), wt), "dziś o 20:00, z: Jan K.");
        eq(Plan.when(Plan.event("x", "2026-12-23", "2026-12-24", "06:00", "", "Zakopane", "adi", "wyjazd", "", "", 1440, 0, false), wt), "Adi, jutro, wyjazd o 6:00");
        eq(Plan.when(Plan.event("x", "2026-12-29", "", "", "", "Kino", "raz", "wyjscie", "Rynek", "", 1440, 0, false), wt), "Razem, za tydzień, wt 29 grudnia, Rynek");
        System.out.println("widget i przypomnienia ok");
    }
}
