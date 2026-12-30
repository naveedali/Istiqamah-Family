"""Builds the offline city list the app searches (composeResources/files/cities/cities.tsv).

The data is GeoNames (https://www.geonames.org), CC BY 4.0, taken from two published packages:

    pip download geonamescache==3.0.2 --no-deps    # places over 1,000 people, with time zones
    npm pack cities.json@1.1.67                    # names of regions and districts

Unpack both, then run:

    python3 -I tools/cities/build_cities.py <geonamescache>/data <cities.json>/package \
        shared/src/commonMain/composeResources/files/cities/cities.tsv

Output (UTF-8). A header, a blank line, then one place per line, biggest first:

    Z <zone id>
    R <country code> <country> <region>
    (blank)
    <region index> <folded name|other names> <name> <latitude> <longitude> <zone index> [<district>]

Fields are separated by tabs. Names are "folded" (lower case, no accents) exactly as
CityDirectory.fold does in Kotlin; CityDirectoryTest checks that the two agree.
"""
import json
import re
import sys
import unicodedata
from collections import Counter
from pathlib import Path

ALIAS_MIN_POPULATION = 15_000

COUNTRY_NAMES = {
    "PS": "Palestine",
    "TR": "Türkiye",
    "NL": "Netherlands",
    "BQ": "Caribbean Netherlands",
    "AX": "Åland Islands",
    "CW": "Curaçao",
    "RE": "Réunion",
    "BL": "Saint Barthélemy",
}

# Zones added or renamed after Android 8 shipped would crash an old phone, so use an older zone
# that keeps the same clock today.
ZONES = {
    "America/Ciudad_Juarez": "America/Denver",
    "America/Coyhaique": "America/Punta_Arenas",
    "America/Nuuk": "America/Godthab",
    "Asia/Qostanay": "Asia/Aqtobe",
    "Europe/Kyiv": "Europe/Kiev",
}

SPECIAL = {
    "ß": "ss", "æ": "ae", "œ": "oe", "ø": "o", "đ": "d", "ð": "d", "ł": "l", "ı": "i", "ə": "e",
    "þ": "th", "ħ": "h", "ŋ": "n", "ɓ": "b", "ɗ": "d", "ƙ": "k", "ŧ": "t",
    # One spelling for letters that Arabic and Urdu keyboards type differently.
    "ي": "ی", "ى": "ی", "ك": "ک", "ة": "ه", "ہ": "ه", "ھ": "ه", "ۃ": "ه",
}
APOSTROPHES = "'’‘`´ʻʼʿʾ′ʹ"


def fold(text):
    out = []
    for c in unicodedata.normalize("NFKD", text.lower()):
        if unicodedata.category(c) == "Mn" or c in APOSTROPHES:
            continue
        c = SPECIAL.get(c, c)
        out.append(c if c.isalnum() else " ")
    return " ".join("".join(out).split())


def script_ok(alias):
    scripts = {unicodedata.name(c, "?").split()[0] for c in alias if c.isalpha()}
    return scripts in ({"LATIN"}, {"ARABIC"})


def number(value):
    return f"{value:.3f}".rstrip("0").rstrip(".")


def clean(text):
    return re.sub(r"\s+", " ", text).strip()


def main(geonames, regions_dir, target):
    load = lambda path: json.loads(Path(path).read_text(encoding="utf-8"))
    places = sorted(load(f"{geonames}/cities1000.json").values(), key=lambda p: (-p["population"], p["geonameid"]))
    countries = {code: clean(c["name"]) for code, c in load(f"{geonames}/countries.json").items()} | COUNTRY_NAMES
    admin1 = {a["code"]: clean(a["name"]) for a in load(f"{regions_dir}/admin1.json")}
    admin2 = {a["code"]: clean(a["name"]) for a in load(f"{regions_dir}/admin2.json")}
    districts = {}
    for c in load(f"{regions_dir}/cities.json"):
        key = (c["name"], c["country"], round(float(c["lat"]), 3), round(float(c["lng"]), 3))
        districts[key] = admin2.get(f"{c['country']}.{c['admin1']}.{c['admin2']}", "")

    same_label = Counter((p["name"], p["countrycode"], p["admin1code"]) for p in places)
    zones, regions, lines, seen = {}, {}, [], set()
    for p in places:
        name, code = clean(p["name"]), p["countrycode"]
        region = admin1.get(f"{code}.{p['admin1code']}", "")
        # Matches the city list the app started with.
        if p["name"] == "Jerusalem" and code == "IL":
            code = "PS"
        names = [fold(name)]
        if p["population"] >= ALIAS_MIN_POPULATION:
            for alias in p["alternatenames"]:
                folded = fold(alias) if script_ok(alias) else ""
                # Short ones are mostly airport codes; "shanghai city" adds nothing to "shanghai".
                if len(folded) > 3 and not any(f"{folded} ".startswith(f"{n} ") for n in names):
                    names.append(folded)
        # A district is only needed to tell apart two places with the same name and region.
        district = ""
        if same_label[(p["name"], p["countrycode"], p["admin1code"])] > 1:
            district = districts.get((p["name"], p["countrycode"], round(p["latitude"], 3), round(p["longitude"], 3)), "")
        # Same name, region and district: nobody could tell them apart, so keep the biggest.
        if (name, code, region, district) in seen:
            continue
        seen.add((name, code, region, district))
        zone = ZONES.get(p["timezone"], p["timezone"])
        fields = [
            str(regions.setdefault((code, countries[code], region), len(regions))),
            "|".join(names), name, number(p["latitude"]), number(p["longitude"]),
            str(zones.setdefault(zone, len(zones))),
        ]
        if district:
            fields.append(district)
        lines.append("\t".join(fields))

    header = [f"Z\t{z}" for z in zones] + ["R\t" + "\t".join(r) for r in regions]
    Path(target).write_text("\n".join(header) + "\n\n" + "\n".join(lines) + "\n", encoding="utf-8")
    print(f"{len(lines)} places, {len(regions)} regions, {len(zones)} zones")


if __name__ == "__main__":
    main(*sys.argv[1:4])
