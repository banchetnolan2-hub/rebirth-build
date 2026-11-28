"""Fabrique THE_LAST_DANCE_<version>.mrpack a partir du pack de nonogo2011 :
ajoute des mods (et leurs dependances obligatoires) depuis Modrinth, en retire d'autres,
et met les jars REBIRTH du build dans overrides/mods. Tourne dans la CI (Modrinth y est accessible).
Usage : python make_mrpack.py base.mrpack sortie.mrpack version jar1 jar2 ...
"""
import json, sys, zipfile, urllib.request, urllib.parse, time

# "slug@version" : version imposee (pour coller exactement au serveur)
ADD = ["geckolib@4.8.5", "flowing-fluids@1.0.8", "explosion-overhaul-a-new-level-of-destruction@0.2.3.0", "simple-voice-chat", "simple-hats", "curios", "sophisticated-backpacks", "ars-nouveau", "botania",
       "mowzies-mobs", "small-ships", "simple-planes", "immersive-aircraft", "another-furniture"]
REMOVE_FILES = ["xaeroworldmap", "xaerominimap", "waystones", "twilightforest", "geckolib"]
REMOVE_CONFIG = ["config/xaero", "config/waystones", "config/xaerohud", "config/xaeropatreon"]
API = "https://api.modrinth.com/v2"
UA = {"User-Agent": "banchetnolan2-hub/rebirth-codex (modpack THE LAST DANCE)"}


def get(path, **q):
    url = API + path + ("?" + urllib.parse.urlencode({k: json.dumps(v) for k, v in q.items()}) if q else "")
    for i in range(4):
        try:
            with urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=30) as r:
                return json.load(r)
        except urllib.error.HTTPError as e:
            if e.code == 404: return None
            time.sleep(2 + i * 3)
        except Exception:
            time.sleep(2 + i * 3)
    return None


def env(project):
    m = {"required": "required", "optional": "optional", "unsupported": "unsupported", "unknown": "optional"}
    return {"client": m.get(project.get("client_side"), "required"), "server": m.get(project.get("server_side"), "required")}


def version_for(pid, vid=None, want=None):
    if want:
        vs = get(f"/project/{pid}/version", loaders=["forge"], game_versions=["1.20.1"]) or []
        for v in vs:
            if want in v["version_number"]: return v
        return None
    if vid:
        v = get("/version/" + vid)
        if v and "forge" in v["loaders"] and "1.20.1" in v["game_versions"]: return v
    vs = get(f"/project/{pid}/version", loaders=["forge"], game_versions=["1.20.1"])
    if not vs: return None
    # les versions « Neo » (NeoForge) peuvent dependre d'autres mods (ex. Accessories au lieu de Curios) : on prend la vraie version Forge
    forge = [v for v in vs if "neo" not in v["version_number"].lower()] or vs
    rel = [v for v in forge if v["version_type"] == "release"] or forge
    return rel[0]


def main():
    base, out, ver, jars = sys.argv[1], sys.argv[2], sys.argv[3], sys.argv[4:]
    zin = zipfile.ZipFile(base)
    idx = json.loads(zin.read("modrinth.index.json"))
    files = [f for f in idx["files"] if not any(r in f["path"].lower() for r in REMOVE_FILES)]
    have = set()
    for f in files:
        for u in f["downloads"]:
            if "/data/" in u: have.add(u.split("/data/")[1].split("/")[0])
    report = []
    todo = [(s, None, True) for s in ADD]
    while todo:
        slug, vid, asked = todo.pop(0)
        want = None
        if "@" in slug: slug, want = slug.split("@", 1)
        proj = get("/project/" + slug)
        if not proj:
            report.append(f"INTROUVABLE sur Modrinth : {slug} (a ajouter a la main)")
            continue
        if proj["id"] in have: continue
        v = version_for(proj["id"], vid, want)
        if not v:
            report.append(f"PAS DE VERSION Forge 1.20.1 {want or ''} : {proj['title']} (a ajouter a la main)")
            continue
        fl = next((x for x in v["files"] if x.get("primary")), v["files"][0])
        files.append({"path": "mods/" + fl["filename"], "hashes": {"sha1": fl["hashes"]["sha1"], "sha512": fl["hashes"]["sha512"]},
                      "env": env(proj), "downloads": [fl["url"]], "fileSize": fl["size"]})
        have.add(proj["id"])
        report.append(("AJOUTE : " if asked else "  + dependance : ") + f"{proj['title']} {v['version_number']}")
        for d in v.get("dependencies", []):
            if d.get("dependency_type") == "required" and d.get("project_id") and d["project_id"] not in have:
                todo.append((d["project_id"], d.get("version_id"), False))
    idx["files"] = files
    idx["versionId"] = ver
    zout = zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED)
    zout.writestr("modrinth.index.json", json.dumps(idx, indent=1))
    for n in zin.namelist():
        if n == "modrinth.index.json": continue
        low = n.lower()
        if any(low.startswith("overrides/" + c) for c in REMOVE_CONFIG): continue
        if low.startswith("overrides/mods/rebirth") or low.startswith("overrides/mods/twilightforest") or low.startswith("overrides/config/twilightforest"): continue
        zout.writestr(n, zin.read(n))
    for j in jars:
        zout.write(j, "overrides/mods/" + j.replace("\\", "/").split("/")[-1])
    zout.close()
    open(out + ".txt", "w").write("\n".join(report) + "\n")
    print("\n".join(report))


if __name__ == "__main__":
    main()
