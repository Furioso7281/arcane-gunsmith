import json, os
PROJECT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ROOT = os.path.join(PROJECT, "src", "main", "resources")
ASSETS = os.path.join(ROOT, "assets", "arcane_gunsmith")
DATA = os.path.join(ROOT, "data", "arcane_gunsmith")

# model
with open(os.path.join(ASSETS, "models", "item", "supreme_pendant.json"), "w", encoding="utf-8") as f:
    json.dump({"parent": "arcane_gunsmith:item/pendant_base"}, f, indent=2)
    f.write("\n")

# recipe: top row gale/tide/flame, middle nether_star/void/nether_star, bottom earth/order/chaos
recipe = {
    "type": "minecraft:crafting_shaped",
    "category": "equipment",
    "pattern": ["GTF", "SVS", "EOC"],
    "key": {
        "G": {"item": "arcane_gunsmith:gale_pendant"},
        "T": {"item": "arcane_gunsmith:tide_pendant"},
        "F": {"item": "arcane_gunsmith:flame_pendant"},
        "E": {"item": "arcane_gunsmith:earth_pendant"},
        "O": {"item": "arcane_gunsmith:order_pendant"},
        "C": {"item": "arcane_gunsmith:chaos_pendant"},
        "S": {"item": "minecraft:nether_star"},
        "V": {"item": "arcane_gunsmith:void_pendant"}
    },
    "result": {"id": "arcane_gunsmith:supreme_pendant", "count": 1}
}
with open(os.path.join(DATA, "recipe", "supreme_pendant.json"), "w", encoding="utf-8") as f:
    json.dump(recipe, f, indent=2)
    f.write("\n")

# add to curios tag
tag_path = os.path.join(ROOT, "data", "curios", "tags", "item", "gunsmith_pendant.json")
tag = json.load(open(tag_path, encoding="utf-8"))
if "arcane_gunsmith:supreme_pendant" not in tag["values"]:
    tag["values"].append("arcane_gunsmith:supreme_pendant")
with open(tag_path, "w", encoding="utf-8") as f:
    json.dump(tag, f, indent=2)
    f.write("\n")
print("supreme resources done")
