#!/usr/bin/env python3
"""Writes the medicine register that the app has with it, from Fimea's open data (docs/med-register.md).

update-med-register.py              downloads the register (200 MB) first
update-med-register.py <file.xml>   uses a file that is there already
update-med-register.py <file.xml> <file.tsv>   writes somewhere else
"""
import re
import sys
import tempfile
import urllib.request
import xml.etree.ElementTree as ET
from datetime import date
from pathlib import Path

URL = "https://data.pilvi.fimea.fi/avoin-data/Perusrekisteri.xml"
REGISTER = Path(__file__).parent.parent / "androidApp/src/main/assets/med-register.tsv"
# Packs that were withdrawn earlier are hardly in anybody's cupboard.
YEARS_KEPT = 5


def text(element, path):
    """One line without tabs, which separate the columns."""
    return re.sub(r"\s+", " ", element.findtext(path) or "").strip()


def read(source):
    """The register's date, its packs as (number, med, is on sale, withdrawn on), and its human meds by their ID."""
    day, packs, meds = None, [], {}
    for _, element in ET.iterparse(source):
        if element.tag == "Versiotiedot":
            day = date.fromisoformat(text(element, "Ajopvm"))
        elif element.tag == "Pakkaus":
            on_sale = text(element, "Kaupanolo/Kaupan") == "1"
            packs.append((text(element, "VNR-numero"), element.get("Laakevalmiste-ref"), on_sale, text(element, "Kaupanolo/Kaupastapoistumispaiva")))
            element.clear()
        elif element.tag == "Laakevalmiste":
            if text(element, "HUM") == "1":
                code = element.find("ATC-koodi")
                ingredient = "" if code is None else re.sub(r"\s+", " ", code.get("value") or "").strip()
                meds[element.get("id")] = (text(element, "Kauppanimi"), text(element, "Vahvuus"), ingredient)
            element.clear()
    return day, packs, meds


def rows(day, packs, meds):
    oldest = f"{day.year - YEARS_KEPT}"
    found = {}
    for number, med, on_sale, withdrawn in packs:
        if re.fullmatch(r"\d{6}", number) and med in meds and meds[med][0] and (on_sale or withdrawn >= oldest):
            found.setdefault(number, set()).add(meds[med])
    # A number that means several meds names none.
    return [(number, *names.pop()) for number, names in sorted(found.items()) if len(names) == 1]


def write(source, target):
    day, packs, meds = read(source)
    if day is None:
        raise SystemExit("The register has no date: has its format changed?")
    lines = ["\t".join(row) for row in rows(day, packs, meds)]
    if not lines:
        raise SystemExit("No packs were found: has the register's format changed?")
    Path(target).write_text("\n".join([day.isoformat(), *lines]) + "\n", encoding="utf-8")
    print(f"{len(lines)} packs as of {day} in {target}")


def main(arguments):
    target = arguments[1] if len(arguments) > 1 else REGISTER
    if arguments:
        write(arguments[0], target)
        return
    with tempfile.NamedTemporaryFile(suffix=".xml") as file:
        urllib.request.urlretrieve(URL, file.name)
        write(file.name, target)


if __name__ == "__main__":
    main(sys.argv[1:])
