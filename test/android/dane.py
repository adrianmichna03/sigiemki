"""Zmyślone wydarzenia na najbliższe dni (argument: malo, duzo albo teraz), zapisane tak, jak aplikacja trzyma je w telefonie."""
import html
import json
import sys
from datetime import datetime, timedelta
from zoneinfo import ZoneInfo

now: datetime = datetime.now(ZoneInfo("Europe/Warsaw"))
soon: datetime = now + timedelta(minutes=62)  # przypomnienie godzinę przed, czyli za około 2 minuty


def ev(day: int, who: str, kind: str, title: str, start: str = "", end: str = "", **more: object) -> dict[str, object]:
    return {"d": str(now.date() + timedelta(days=day)), "w": who, "k": kind, "t": title, "h": start, "e": end, "r": -1, **more}


CALM: list[dict[str, object]] = [
    ev(0, "san", "praca", "Praca", "20:00", "08:00", z=["Jan K."]),
    ev(1, "adi", "zdrowie", "Dentysta", "10:00"),
    ev(1, "raz", "wyjscie", "Kino", "18:30"),
    ev(2, "san", "studia", "Anatomia, wykład", "08:30", "17:30"),
]
BUSY: list[dict[str, object]] = [
    *CALM,
    ev(1, "adi", "studia", "Matematyka, wykład", "12:00", "13:30"),
    ev(1, "adi", "studia", "Fizyka, laboratorium", "14:00", "15:30"),
    ev(1, "san", "praca", "Praca", "08:00", "20:00"),
    ev(2, "san", "egzamin", "Chemia", "18:00"),
    ev(2, "raz", "urodziny", "Urodziny mamy"),
    ev(2, "adi", "inne", "Mechanik", "12:00"),
    *[ev(0, "adi", "inne", t, soon.strftime("%H:%M"), d=str(soon.date()), r=60) for t in ("Zakupy", "Fryzjer", "Poczta")],
    ev(0, "raz", "wyjscie", "Teatr", soon.strftime("%H:%M"), d=str(soon.date()), r=60, a=True),
]
late: datetime = now + timedelta(minutes=30)  # czas przypomnienia minął pół godziny temu, więc dzwoni od razu
NOW: list[dict[str, object]] = [ev(0, "san", "egzamin", "Anatomia", late.strftime("%H:%M"), d=str(late.date()), r=60, a=True, p="aula A")]
events: list[dict[str, object]] = {"malo": CALM, "duzo": BUSY, "teraz": NOW}[sys.argv[1]]
for i, e in enumerate(events):
    e["id"] = f"x{i}"

print("<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>")
print(f'<string name="events">{html.escape(json.dumps(events, ensure_ascii=False))}</string>')
print('<string name="token">test</string>')
if events is NOW:
    print('<long name="shown" value="0" />')
print('</map>')
