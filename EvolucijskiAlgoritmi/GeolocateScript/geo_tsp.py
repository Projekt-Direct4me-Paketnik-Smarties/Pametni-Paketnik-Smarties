"""Geokodiranje paketnikov (Nominatim) + matrika cestnih razdalj (OSRM).
Zagon:  python geo_tsp.py          -> koordinate.csv
        python geo_tsp.py matrika  -> direct4me_razdalja.tsp (metri), direct4me_cas.tsp (sekunde)
"""
import csv, json, re, sys, time
from pathlib import Path
from urllib.parse import urlencode
from urllib.request import Request, urlopen

BASE_DIR = Path(__file__).resolve().parent

def get(url):
    req = Request(url, headers={"User-Agent": "studentski-tsp-projekt/1.0"})
    with urlopen(req, timeout=60) as r:
        data = json.load(r)
    time.sleep(1.2)  # javna strežnika: največ 1 zahteva na sekundo
    return data

def search(**params):
    params.update(format="json", limit=1, countrycodes="si")
    return get("https://nominatim.openstreetmap.org/search?" + urlencode(params))

def geocode(mesto, naslov):
    mesto = mesto.split(" - ")[-1].split("/")[0]
    naslov = re.sub(r"(\d+) ([A-Za-z])$", r"\1\2", naslov)   # "2 C" -> "2C"
    ulica = re.sub(r"\s+\d+\s*[A-Za-z]?$", "", naslov)       # brez hišne številke
    poskusi = [
        ("tocno", dict(street=naslov, city=mesto)),
        ("preveri", dict(q=f"{naslov}, {mesto}")),
        ("preveri", dict(q=naslov)),
        ("samo_ulica", dict(q=f"{ulica}, {mesto}")),
    ]
    for status, params in poskusi:
        r = search(**params)
        if r:
            return r[0]["lat"], r[0]["lon"], status, r[0]["display_name"]
    return "", "", "ROCNO", ""

def koordinate():
    done = {}
    coordinate_file = BASE_DIR / "koordinate.csv"
    if coordinate_file.exists():
        with coordinate_file.open(encoding="utf-8") as f:
            done = {r["id"]: r for r in csv.DictReader(f)}
    with (BASE_DIR / "paketniki.csv").open(encoding="utf-8") as f:
        rows = list(csv.DictReader(f))
    fields = list(rows[0]) + ["lat", "lon", "status", "najdeno"]
    with coordinate_file.open("w", newline="", encoding="utf-8") as f:
        w = csv.DictWriter(f, fields)
        w.writeheader()
        for row in rows:
            old = done.get(row["id"])
            if old and old["lat"]:
                row = old  # že najdeno ali ročno popravljeno
            else:
                row.update(zip(fields[-4:], geocode(row["mesto"], row["naslov"])))
            w.writerow(row)
            f.flush()
            print(row["id"], row["mesto"], row["naslov"], "->", row["status"])

def matrika(blok=50):
    with (BASE_DIR / "koordinate.csv").open(encoding="utf-8") as f:
        rows = list(csv.DictReader(f))
    with (BASE_DIR / "paketniki.csv").open(encoding="utf-8") as f:
        source_rows = list(csv.DictReader(f))
    source_ids = [r["id"] for r in source_rows]
    coordinate_ids = [r["id"] for r in rows]
    if coordinate_ids != source_ids or len(set(coordinate_ids)) != len(coordinate_ids):
        sys.exit("Vrstni red ali ID-ji v koordinate.csv se ne ujemajo s paketniki.csv.")
    manjka = [r["id"] for r in rows if not r["lat"]]
    if manjka:
        sys.exit(f"Koordinate niso popolne. Manjkajoči id-ji: {manjka}")
    try:
        for row in rows:
            lat, lon = float(row["lat"]), float(row["lon"])
            if not (-90 <= lat <= 90 and -180 <= lon <= 180):
                raise ValueError
    except ValueError:
        sys.exit("Koordinate vsebujejo neveljavno širino ali dolžino.")
    tocke = [f'{r["lon"]},{r["lat"]}' for r in rows]   # OSRM: najprej lon!
    n = len(tocke)
    M = {k: [[0] * n for _ in range(n)] for k in ("distances", "durations")}
    for i in range(0, n, blok):
        for j in range(0, n, blok):
            src, dst = tocke[i:i+blok], tocke[j:j+blok]
            url = ("https://router.project-osrm.org/table/v1/driving/"
                   + ";".join(src + dst)
                   + "?annotations=distance,duration&sources="
                   + ";".join(map(str, range(len(src))))
                   + "&destinations="
                   + ";".join(map(str, range(len(src), len(src) + len(dst)))))
            odgovor = get(url)
            for kljuc, D in M.items():
                for a, vrsta in enumerate(odgovor[kljuc]):
                    for b, d in enumerate(vrsta):
                        if d is None:
                            sys.exit(f"Ni poti med {i+a} in {j+b}")
                        D[i+a][j+b] = round(d)
            print(f"blok {i},{j}")
    shrani("direct4me_razdalja", M["distances"])
    shrani("direct4me_cas", M["durations"])

def shrani(ime, D):
    output = BASE_DIR.parent / "TSP" / (ime + ".tsp")
    with output.open("w", encoding="utf-8") as f:
        f.write(f"NAME : {ime}\nTYPE : ATSP\nDIMENSION : {len(D)}\n"
                "EDGE_WEIGHT_TYPE : EXPLICIT\nEDGE_WEIGHT_FORMAT : FULL_MATRIX\n"
                "EDGE_WEIGHT_SECTION\n")
        for vrsta in D:
            f.write(" ".join(map(str, vrsta)) + "\n")
        f.write("EOF\n")

if __name__ == "__main__":
    matrika() if "matrika" in sys.argv else koordinate()