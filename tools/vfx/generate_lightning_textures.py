import math
import random
from PIL import Image, ImageDraw, ImageFilter

def create_lightning_textures():
    out_dir = r"src/main/resources/assets/arsmagica2/textures/misc/vfx"
    random.seed(42)

    # -------------------------------------------------------------
    # 1. lightning_sigil.png (1024x1024) - Ground Electric Runic Matrix
    # -------------------------------------------------------------
    W, H = 1024, 1024
    img_sigil = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    draw = ImageDraw.Draw(img_sigil)
    cx, cy = W // 2, H // 2

    C_WHITE = (255, 255, 255, 250)
    C_CYAN = (0, 229, 255, 220)
    C_BLUE = (56, 189, 248, 180)
    C_DEEP = (99, 102, 241, 140)
    C_GOLD = (254, 240, 138, 200)

    # Concentric circles
    for r, col, w in [
        (480, C_DEEP, 3), (460, C_CYAN, 4), (435, C_WHITE, 2),
        (350, C_BLUE, 2), (320, C_CYAN, 3), (250, C_DEEP, 2),
        (180, C_WHITE, 3), (120, C_CYAN, 2), (60, C_WHITE, 4)
    ]:
        draw.ellipse([cx - r, cy - r, cx + r, cy + r], outline=col, width=w)

    # Outer 16 Hexagonal nodes
    for i in range(16):
        ang = i * (2 * math.pi / 16)
        nx = cx + 460 * math.cos(ang)
        ny = cy + 460 * math.sin(ang)
        # Small hex node
        hex_pts = [(nx + 14 * math.cos(a), ny + 14 * math.sin(a)) for a in [a * math.pi / 3 for a in range(6)]]
        draw.polygon(hex_pts, outline=C_CYAN, fill=(0, 229, 255, 40))
        draw.ellipse([nx - 4, ny - 4, nx + 4, ny + 4], fill=C_WHITE)

    # 12-pointed Star Polygon
    pts_star1 = []
    pts_star2 = []
    for i in range(12):
        ang = i * (2 * math.pi / 12)
        r_out = 435
        r_in = 280
        pts_star1.append((cx + r_out * math.cos(ang), cy + r_out * math.sin(ang)))
        pts_star2.append((cx + r_in * math.cos(ang + math.pi / 12), cy + r_in * math.sin(ang + math.pi / 12)))

    for i in range(12):
        draw.line([pts_star1[i], pts_star2[i]], fill=C_CYAN, width=2)
        draw.line([pts_star2[i], pts_star1[(i + 1) % 12]], fill=C_CYAN, width=2)
        draw.line([cx, cy, pts_star1[i][0], pts_star1[i][1]], fill=C_BLUE, width=1)

    # Jagged lightning discharge branches radiating outward
    for i in range(24):
        ang = i * (2 * math.pi / 24) + random.uniform(-0.05, 0.05)
        curr_x, curr_y = cx + 80 * math.cos(ang), cy + 80 * math.sin(ang)
        dist = 80
        while dist < 450:
            step = random.uniform(25, 45)
            dist += step
            tang = ang + random.uniform(-0.35, 0.35)
            next_x = cx + dist * math.cos(tang)
            next_y = cy + dist * math.sin(tang)
            draw.line([(curr_x, curr_y), (next_x, next_y)], fill=C_WHITE if dist < 300 else C_CYAN, width=2 if dist < 250 else 1)
            # Minor fork
            if random.random() < 0.35:
                fork_ang = tang + random.choice([-0.5, 0.5])
                draw.line([(next_x, next_y), (next_x + 30 * math.cos(fork_ang), next_y + 30 * math.sin(fork_ang))], fill=C_BLUE, width=1)
            curr_x, curr_y = next_x, next_y

    # Central Core Diamond
    r_c = 45
    draw.polygon([(cx, cy - r_c), (cx + r_c, cy), (cx, cy + r_c), (cx - r_c, cy)], outline=C_WHITE, fill=(255, 255, 255, 120))
    draw.ellipse([cx - 20, cy - 20, cx + 20, cy + 20], fill=C_WHITE)

    glow_sigil = img_sigil.filter(ImageFilter.GaussianBlur(radius=3))
    final_sigil = Image.alpha_composite(glow_sigil, img_sigil)
    final_sigil.save(f"{out_dir}/lightning_sigil.png", "PNG")
    print("lightning_sigil.png generated")

    # -------------------------------------------------------------
    # 2. lightning_shockwave.png (512x512) - Expanding Electric Plasma Ring
    # -------------------------------------------------------------
    W2, H2 = 512, 512
    img_shock = Image.new("RGBA", (W2, H2), (0, 0, 0, 0))
    draw2 = ImageDraw.Draw(img_shock)
    cx2, cy2 = W2 // 2, H2 // 2

    # Multiple jagged concentric shock bands
    for base_r in [190, 165, 140, 110]:
        num_pts = 64
        pts = []
        for i in range(num_pts):
            a = i * (2 * math.pi / num_pts)
            jitter = random.uniform(-6, 6)
            pts.append((cx2 + (base_r + jitter) * math.cos(a), cy2 + (base_r + jitter) * math.sin(a)))
        for i in range(num_pts):
            p1 = pts[i]
            p2 = pts[(i + 1) % num_pts]
            draw2.line([p1, p2], fill=C_WHITE if base_r >= 165 else C_CYAN, width=3 if base_r >= 165 else 2)

    # Arcing tendrils between inner and outer ring
    for i in range(32):
        a = i * (2 * math.pi / 32) + random.uniform(-0.1, 0.1)
        x1 = cx2 + 110 * math.cos(a)
        y1 = cy2 + 110 * math.sin(a)
        xm = cx2 + 150 * math.cos(a + random.uniform(-0.2, 0.2))
        ym = cy2 + 150 * math.sin(a + random.uniform(-0.2, 0.2))
        x2 = cx2 + 195 * math.cos(a + random.uniform(-0.1, 0.1))
        y2 = cy2 + 195 * math.sin(a + random.uniform(-0.1, 0.1))
        draw2.line([(x1, y1), (xm, ym)], fill=C_CYAN, width=2)
        draw2.line([(xm, ym), (x2, y2)], fill=C_WHITE, width=2)

    glow_shock = img_shock.filter(ImageFilter.GaussianBlur(radius=2))
    final_shock = Image.alpha_composite(glow_shock, img_shock)
    final_shock.save(f"{out_dir}/lightning_shockwave.png", "PNG")
    print("lightning_shockwave.png generated")

if __name__ == "__main__":
    create_lightning_textures()
