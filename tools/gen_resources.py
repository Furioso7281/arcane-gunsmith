import json, os

PROJECT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ROOT = os.path.join(PROJECT, "src", "main", "resources")
ASSETS = os.path.join(ROOT, "assets", "arcane_gunsmith")
DATA = os.path.join(ROOT, "data", "arcane_gunsmith")

tiers = [
    ("crude_pendant", "plank_greatwood", "minecraft:copper_ingot", "minecraft:iron_ingot", None),
    ("common_pendant", "quicksilver", "minecraft:gold_ingot", "arcane_gunsmith:crude_pendant", None),
    ("flame_pendant", None, "minecraft:blaze_rod", "minecraft:ender_eye", "ignis"),
    ("earth_pendant", None, "minecraft:emerald", "minecraft:ender_eye", "terra"),
    ("gale_pendant", None, "minecraft:feather", "minecraft:ender_eye", "aer"),
    ("tide_pendant", None, "minecraft:kelp", "minecraft:ender_eye", "aqua"),
    ("order_pendant", None, "minecraft:quartz", "minecraft:ender_eye", "ordo"),
    ("chaos_pendant", None, "minecraft:rotten_flesh", "minecraft:ender_eye", "perditio"),
    ("arcane_pendant", "minecraft:ghast_tear", "thaumaturge:ingot_thaumium", "arcane_gunsmith:common_pendant", None),
    ("void_pendant", "minecraft:echo_shard", "thaumaturge:void_seed", "arcane_gunsmith:arcane_pendant", None),
    ("origin_pendant", "thaumaturge:ingot_void", "thaumaturge:eldritch_eye", "arcane_gunsmith:void_pendant", None),
]

def corner_stub(item_id, aspect):
    if aspect:
        return {"type": "neoforge:components",
                "items": "thaumaturge:essentia_crystal",
                "components": {"thaumaturge:crystal_aspect": {"aspect": "thaumaturge:" + aspect, "amount": 1}},
                "strict": False}
    if ":" in item_id:
        return {"item": item_id}
    return {"item": "thaumaturge:" + item_id}

# models
base = {
    "parent": "minecraft:item/generated",
    "textures": {
        "layer0": "arcane_gunsmith:item/pendant_ring",
        "layer1": "arcane_gunsmith:item/pendant_center"
    }
}
os.makedirs(os.path.join(ASSETS, "models", "item"), exist_ok=True)
with open(os.path.join(ASSETS, "models", "item", "pendant_base.json"), "w", encoding="utf-8") as f:
    json.dump(base, f, indent=2)
    f.write("\n")
for tier_id, corner, edge, center, aspect in tiers:
    with open(os.path.join(ASSETS, "models", "item", tier_id + ".json"), "w", encoding="utf-8") as f:
        json.dump({"parent": "arcane_gunsmith:item/pendant_base"}, f, indent=2)
        f.write("\n")

# recipes
rdir = os.path.join(DATA, "recipe")
os.makedirs(rdir, exist_ok=True)
for name in ("gunsmith_pendant.json", "pendant_assembly.json"):
    p = os.path.join(rdir, name)
    if os.path.exists(p):
        os.remove(p)
for tier_id, corner, edge, center, aspect in tiers:
    recipe = {
        "type": "minecraft:crafting_shaped",
        "category": "equipment",
        "pattern": ["CEC", "ENE", "CEC"],
        "key": {
            "C": corner_stub(corner, aspect),
            "E": {"item": edge},
            "N": {"item": center}
        },
        "result": {"id": "arcane_gunsmith:" + tier_id, "count": 1}
    }
    with open(os.path.join(rdir, tier_id + ".json"), "w", encoding="utf-8") as f:
        json.dump(recipe, f, indent=2)
        f.write("\n")

# curio tag
tag_dir = os.path.join(ROOT, "data", "curios", "tags", "item")
os.makedirs(tag_dir, exist_ok=True)
with open(os.path.join(tag_dir, "gunsmith_pendant.json"), "w", encoding="utf-8") as f:
    json.dump({"replace": False, "values": ["arcane_gunsmith:" + t[0] for t in tiers]}, f, indent=2)
    f.write("\n")

print("models", len(tiers) + 1, "recipes", len(tiers))
