#!/usr/bin/env python3
"""Lists which sprite of the game shows an item in a text, for the pictures on menu buttons (MenuIcons).

One line per item: "item" for the sprite item/<item>, otherwise "item=<sprite>". Only names, no pictures. Run it for a
new Minecraft version: python3 scripts/menu_icons.py <client.jar> > src/main/resources/menu-icons.txt
"""
import json, re, sys, zipfile
z = zipfile.ZipFile(sys.argv[1]); names = set(z.namelist())
A = "assets/minecraft/"
def load(p): return json.loads(z.read(A + p)) if A + p in names else {}
def bare(r): return r.split(":")[-1]
def has(t): return A + "textures/" + t + ".png" in names
def models(node):
    if isinstance(node, dict):
        if node.get("type", "").endswith(":model") or node.get("type") == "model":
            yield bare(node["model"])
        for k, v in node.items():
            if k == "base" and isinstance(v, str): yield bare(v)
            else: yield from models(v)
    elif isinstance(node, list):
        for v in node: yield from models(v)
def textures(m):
    found = {}
    while m:
        d = load("models/" + m + ".json")
        for k, v in d.get("textures", {}).items(): found.setdefault(k, v["sprite"] if isinstance(v, dict) else v)
        m = bare(d["parent"]) if "parent" in d else None
    def res(v, n=0):
        return found.get(v[1:]) and res(found[v[1:]], n + 1) if v.startswith("#") and n < 9 else (None if v.startswith("#") else bare(v))
    return {k: res(v) for k, v in found.items()}
# Drawn in 3D by the game or in several steps: the nearest flat picture
OWN = {
    "clock": "item/clock_00", "compass": "item/compass_00", "recovery_compass": "item/recovery_compass_00",
    "chest": "item/chest_minecart", "trapped_chest": "item/chest_minecart", "ender_chest": "item/ender_eye",
    "player_head": "item/name_tag", "beacon": "item/nether_star", "conduit": "item/heart_of_the_sea",
}
def own(item):
    if item in OWN: return OWN[item]
    if item.endswith("_banner"): return "item/flower_banner_pattern"
    if item.endswith("_bed") and has("block/" + item[:-3] + "wool"): return "block/" + item[:-3] + "wool"
    if item.endswith(("_skull", "_head")): return "gui:mob_effect/wither"
    return None
out = []
for n in sorted(names):
    m = re.fullmatch(A + r"items/(\w+)\.json", n)
    if not m: continue
    item = m.group(1); pick = None
    if has("item/" + item): pick = "item/" + item
    elif own(item): pick = own(item)
    else:
        for model in models(load("items/" + item + ".json")):
            t = textures(model)
            for k in ("layer0", "front", "side", "all", "texture", "end", "top", "wall", "cross", "plant", "pattern", "particle", *t):
                if t.get(k) and has(t[k]) and t[k].split("/")[0] in ("item", "block"): pick = t[k]; break
            if pick: break
    if pick: out.append(item if pick == "item/" + item else f"{item}={pick}")
    else: print("none", item, file=sys.stderr)
print("\n".join(out))
