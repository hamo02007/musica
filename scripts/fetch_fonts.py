#!/usr/bin/env python3
"""ينزّل خطوط IBM Plex Sans Arabic وInter (رخصة OFL) إلى assets/fonts أثناء البناء السحابي.
إذا تعذّر التنزيل يكمل البناء، ويستخدم التطبيق خط النظام."""
import io, os, sys, urllib.request, zipfile

OUT = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "assets", "fonts")
os.makedirs(OUT, exist_ok=True)
UA = {"User-Agent": "musiqa-build"}

def get(url):
    req = urllib.request.Request(url, headers=UA)
    with urllib.request.urlopen(req, timeout=60) as r:
        return r.read()

ok = True
for w in ["Regular", "Medium", "SemiBold", "Bold"]:
    name = f"IBMPlexSansArabic-{w}.ttf"
    try:
        data = get(f"https://github.com/google/fonts/raw/main/ofl/ibmplexsansarabic/{name}")
        if len(data) < 10000:
            raise ValueError("file too small")
        open(os.path.join(OUT, name), "wb").write(data)
        print("ok", name, len(data))
    except Exception as e:
        ok = False
        print("::warning::could not fetch", name, e)

try:
    z = zipfile.ZipFile(io.BytesIO(get("https://github.com/rsms/inter/releases/download/v4.0/Inter-4.0.zip")))
    wanted = {f"Inter-{w}.ttf" for w in ["Regular", "Medium", "SemiBold", "Bold"]}
    found = set()
    for n in z.namelist():
        base = n.rsplit("/", 1)[-1]
        if base in wanted and base not in found and "/ttf/" in n:
            open(os.path.join(OUT, base), "wb").write(z.read(n))
            found.add(base)
            print("ok", base)
    if found != wanted:
        print("::warning::Inter incomplete:", wanted - found)
except Exception as e:
    print("::warning::could not fetch Inter", e)

sys.exit(0)
