import math, os
from PIL import Image

PROJECT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(PROJECT, "src", "main", "resources", "assets", "arcane_gunsmith", "textures", "item")
S = 16
SS = 8  # supersampling

def render(kind):
    img = Image.new("RGBA", (S * SS, S * SS), (0, 0, 0, 0))
    px = img.load()
    cx = cy = (S * SS - 1) / 2.0
    R = 7.0 * SS
    inner = 4.6 * SS
    center_r = 3.9 * SS
    for y in range(S * SS):
        for x in range(S * SS):
            d = math.hypot(x - cx, y - cy)
            if kind == "ring":
                if inner <= d <= R:
                    t = (d - inner) / (R - inner)
                    v = int(150 + 105 * t)
                    a = 255
                    if d > R - 0.55 * SS:
                        v = min(255, v + 45)
                    px[x, y] = (v, v, v, a)
            else:
                if d <= center_r:
                    t = d / center_r
                    v = int(235 - 55 * t)
                    px[x, y] = (v, v, v, 255)
    return img.resize((S, S), Image.LANCZOS)

render("ring").save(OUT + r"\pendant_ring.png")
render("center").save(OUT + r"\pendant_center.png")
print("saved")
