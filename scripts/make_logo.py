from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter, ImageFont


ROOT = Path(__file__).resolve().parents[1]
FONT = ROOT / "app" / "src" / "main" / "res" / "font" / "onest_extrabold.ttf"
OUT = ROOT / "dist" / "bsplan-logo.png"
S = 1280


def blend(a: tuple[int, int, int], b: tuple[int, int, int], t: float) -> tuple[int, int, int]:
    return tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(3))


def gradient_mask(color_a: tuple[int, int, int], color_b: tuple[int, int, int]) -> Image.Image:
    img = Image.new("RGB", (S, S))
    d = ImageDraw.Draw(img)
    for y in range(S):
        d.line((0, y, S, y), fill=blend(color_a, color_b, y / (S - 1)))
    return img


def main() -> None:
    # Deep-blue rounded tile, in BSplan colours (not the reference's violet).
    canvas = gradient_mask((26, 66, 158), (7, 19, 42)).convert("RGBA")
    glow = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    gd.ellipse((-300, -280, 660, 600), fill=(67, 119, 255, 92))
    gd.ellipse((890, 840, 1700, 1650), fill=(48, 89, 210, 65))
    gd.ellipse((760, 560, 1400, 1200), fill=(255, 196, 83, 16))
    canvas = Image.alpha_composite(canvas, glow.filter(ImageFilter.GaussianBlur(150)))

    # Rounded-square tile.
    tile_mask = Image.new("L", (S, S), 0)
    ImageDraw.Draw(tile_mask).rounded_rectangle((0, 0, S - 1, S - 1), 280, fill=255)
    tile = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    tile.paste(canvas, (0, 0), tile_mask)

    # White calendar page.
    left, top, right, bottom = 350, 280, 930, 800
    page_mask = Image.new("L", (S, S), 0)
    ImageDraw.Draw(page_mask).rounded_rectangle((left, top, right, bottom), 82, fill=255)
    page = Image.new("RGBA", (S, S), (245, 248, 255, 255))
    tile.paste(page, (0, 0), page_mask)

    # Header band: blue gradient, rounded only at the top.
    header_mask = Image.new("L", (S, S), 0)
    hd = ImageDraw.Draw(header_mask)
    hd.rounded_rectangle((left, top, right, 560), 82, fill=255)
    hd.rectangle((0, 438, S, S), fill=0)
    header_grad = gradient_mask((88, 134, 255), (46, 100, 232))
    tile.paste(header_grad, (0, 0), header_mask)

    d = ImageDraw.Draw(tile)
    # Binder holes and white rings.
    for cx in (524, 767):
        d.ellipse((cx - 32, 354, cx + 32, 418), fill=(20, 55, 128))
    for cx in (524, 767):
        d.rounded_rectangle((cx - 24, 215, cx + 24, 392), 24, fill=(246, 249, 255))

    # Amber plan tick with rounded ends.
    cmask = Image.new("L", (S, S), 0)
    cd = ImageDraw.Draw(cmask)
    pts = [(510, 590), (625, 705), (800, 510)]
    cd.line(pts, fill=255, width=84, joint="curve")
    for x, y in pts:
        cd.ellipse((x - 42, y - 42, x + 42, y + 42), fill=255)
    tick_grad = gradient_mask((255, 211, 115), (240, 168, 48))
    tile.paste(tick_grad, (0, 0), cmask)

    # BSplan wordmark: "BS" in the brand's lighter blue, "plan" in white.
    f = ImageFont.truetype(str(FONT), 235)
    bs, plan = "BS", "plan"
    w_bs = d.textlength(bs, font=f)
    w_plan = d.textlength(plan, font=f)
    x = round((S - (w_bs + w_plan)) / 2)
    y = 846
    d.text((x, y), bs, font=f, fill="#86ACFF")
    d.text((x + w_bs, y), plan, font=f, fill="#F6F9FF")

    OUT.parent.mkdir(exist_ok=True)
    tile.save(OUT, optimize=True)
    print(OUT, OUT.stat().st_size)


if __name__ == "__main__":
    main()
