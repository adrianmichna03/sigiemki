"""Zmyślone wydarzenia na bieżący i następny tydzień, zapisane tak, jak aplikacja trzyma je w telefonie."""
import html
import json
from datetime import date, datetime, timedelta
from zoneinfo import ZoneInfo

now: datetime = datetime.now(ZoneInfo("Europe/Warsaw"))
monday: date = now.date() - timedelta(days=now.weekday())
soon: datetime = now + timedelta(minutes=62)  # przypomnienie godzinę przed, czyli za około 2 minuty


def ev(day: int, who: str, kind: str, title: str, start: str = "", end: str = "", **more: object) -> dict[str, object]:
    return {"d": str(monday + timedelta(days=day)), "w": who, "k": kind, "t": title, "h": start, "e": end, "r": -1, **more}


events: list[dict[str, object]] = [
    ev(0, "san", "praca", "Praca", "20:00", "08:00", z=["Jan K."]),
    ev(1, "adi", "zdrowie", "Dentysta", "10:00"),
    ev(2, "san", "praca", "Praca", "08:00", "20:00"),
    ev(2, "adi", "inne", "Siłownia", "18:00", "19:30"),
    ev(3, "raz", "urodziny", "Urodziny mamy"),
    ev(4, "san", "studia", "Wykład", "16:00", "20:30", p="zdalnie"),
    ev(4, "adi", "inne", "Mechanik", "12:00"),
    ev(4, "raz", "wyjscie", "Teatr", "21:00"),
    ev(4, "adi", "inne", "Paczka", "09:00"),
    ev(5, "adi", "studia", "Laboratorium", "08:00", "13:00"),
    ev(5, "san", "studia", "Ćwiczenia", "11:00", "15:45"),
    ev(6, "san", "egzamin", "Egzamin próbny", "09:00", "10:30"),
    ev(8, "raz", "wyjazd", "Góry", dk=str(monday + timedelta(days=11))),
    ev(0, "raz", "wyjscie", "Kino", soon.strftime("%H:%M"), d=str(soon.date()), r=60),
]
for i, e in enumerate(events):
    e["id"] = f"x{i}"

print("<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>")
print(f'<string name="events">{html.escape(json.dumps(events, ensure_ascii=False))}</string>')
print('<string name="token">test</string>\n</map>')
