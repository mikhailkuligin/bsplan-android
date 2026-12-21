from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter, ImageFont


ROOT = Path(__file__).resolve().parents[1]
FONTS = ROOT / "app" / "src" / "main" / "res" / "font"
QA = ROOT / "artifacts" / "qa"
DIST = ROOT / "dist"
W, H = 1080, 1350

INK = "#F3F7FF"
MUTED = "#A5B7D3"
BLUE = "#7FABFF"
NAVY = "#DCE8FF"


def font(name: str, size: int) -> ImageFont.FreeTypeFont:
    return ImageFont.truetype(str(FONTS / name), size)


def rgb(hex_color: str) -> tuple[int, int, int]:
    h = hex_color.lstrip("#")
    return tuple(int(h[i : i + 2], 16) for i in (0, 2, 4))


def make_background(kind: str = "promo") -> Image.Image:
    top, bottom = ((9, 16, 31), (12, 25, 47)) if kind == "promo" else ((10, 17, 29), (20, 22, 38))
    bg = Image.new("RGB", (W, H))
    d = ImageDraw.Draw(bg)
    for y in range(H):
        t = y / (H - 1)
        d.line((0, y, W, y), fill=tuple(round(top[i] + (bottom[i] - top[i]) * t) for i in range(3)))
    base = bg.convert("RGBA")
    glow = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    gd.ellipse((560, -300, 1500, 600), fill=(51, 104, 255, 78))
    gd.ellipse((-260, 840, 520, 1620), fill=(66, 128, 255, 42))
    gd.ellipse((640, 710, 1360, 1460), fill=(96, 144, 255, 45))
    if kind == "widget":
        gd.ellipse((700, 760, 1350, 1400), fill=(244, 174, 62, 34))
    base = Image.alpha_composite(base, glow.filter(ImageFilter.GaussianBlur(105)))
    return base


def round_mask(size: tuple[int, int], radius: int) -> Image.Image:
    mask = Image.new("L", size, 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, size[0] - 1, size[1] - 1), radius, fill=255)
    return mask


def paste_rounded(canvas: Image.Image, img: Image.Image, xy: tuple[int, int], radius: int,
                  shadow_alpha: int = 160, shadow_blur: int = 36,
                  shadow_offset: tuple[int, int] = (0, 24), outline: int | None = None) -> None:
    img = img.convert("RGBA")
    img.putalpha(round_mask(img.size, radius))
    shadow = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
    tint = Image.new("RGBA", img.size, (0, 0, 0, shadow_alpha))
    tint.putalpha(img.getchannel("A"))
    shadow.alpha_composite(tint, (xy[0] + shadow_offset[0], xy[1] + shadow_offset[1]))
    canvas.alpha_composite(shadow.filter(ImageFilter.GaussianBlur(shadow_blur)))
    canvas.alpha_composite(img, xy)
    if outline is not None:
        ImageDraw.Draw(canvas).rounded_rectangle(
            (xy[0], xy[1], xy[0] + img.width - 1, xy[1] + img.height - 1),
            radius, outline=outline, width=2,
        )


def draw_tracked(d: ImageDraw.ImageDraw, xy: tuple[int, int], text: str, f: ImageFont.FreeTypeFont,
                 fill: str, tracking: int) -> None:
    x, y = xy
    for ch in text:
        d.text((x, y), ch, font=f, fill=fill)
        x += round(d.textlength(ch, font=f)) + tracking


def wrap(text: str, f: ImageFont.FreeTypeFont, max_width: int, d: ImageDraw.ImageDraw) -> list[str]:
    lines: list[str] = []
    line = ""
    for word in text.split():
        candidate = f"{line} {word}".strip()
        if d.textlength(candidate, font=f) <= max_width or not line:
            line = candidate
        else:
            lines.append(line)
            line = word
    if line:
        lines.append(line)
    return lines


def draw_check(d: ImageDraw.ImageDraw, cx: int, cy: int) -> None:
    d.ellipse((cx - 15, cy - 15, cx + 15, cy + 15), fill="#356DE8")
    d.line((cx - 7, cy, cx - 1, cy + 6, cx + 8, cy - 6), fill="#FFFFFF", width=3, joint="curve")


def rounded_pill(canvas: Image.Image, box: tuple[int, int, int, int], fill_top: str, fill_bottom: str,
                 shadow: bool = True) -> None:
    x0, y0, x1, y1 = box
    w, h = x1 - x0, y1 - y0
    pill = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    d = ImageDraw.Draw(pill)
    for y in range(h):
        t = y / max(1, h - 1)
        c0, c1 = rgb(fill_top), rgb(fill_bottom)
        d.line((0, y, w, y), fill=tuple(round(c0[i] + (c1[i] - c0[i]) * t) for i in range(3)) + (255,))
    pill.putalpha(round_mask((w, h), h // 2))
    if shadow:
        sh = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
        tint = Image.new("RGBA", (w, h), (0, 0, 0, 150))
        tint.putalpha(pill.getchannel("A"))
        sh.alpha_composite(tint, (x0, y0 + 16))
        canvas.alpha_composite(sh.filter(ImageFilter.GaussianBlur(22)))
    canvas.alpha_composite(pill, (x0, y0))


def header(canvas: Image.Image, badge: str) -> ImageDraw.ImageDraw:
    d = ImageDraw.Draw(canvas)
    icon = Image.open(QA / "bsplan-icon.png").convert("RGBA").resize((112, 112), Image.Resampling.LANCZOS)
    paste_rounded(canvas, icon, (72, 58), 28, shadow_alpha=120, shadow_blur=22, shadow_offset=(0, 12))
    d = ImageDraw.Draw(canvas)
    d.text((204, 56), "BSplan", font=font("onest_extrabold.ttf", 68), fill=INK)
    d.text((208, 137), "Календарь, который видно", font=font("onest_medium.ttf", 26), fill=MUTED)

    badge_f = font("onest_semibold.ttf", 21)
    bw = int(d.textlength(badge, font=badge_f)) + 44
    bx0, by0, bx1, by1 = 1008 - bw, 76, 1008, 124
    d.rounded_rectangle((bx0, by0, bx1, by1), radius=24, fill=(17, 33, 63),
                        outline=(86, 125, 206), width=2)
    d.text(((bx0 + bx1) // 2, (by0 + by1) // 2), badge, font=badge_f, fill="#BDD3FF", anchor="mm")
    return d


def make_dark_promo() -> None:
    canvas = make_background("promo")
    d = header(canvas, "Рабочая неделя · 5 дней")

    draw_tracked(d, (77, 230), "КАЛЕНДАРЬ НА КАЖДЫЙ ДЕНЬ", font("onest_extrabold.ttf", 20), BLUE, 3)
    d.text((72, 260), "Весь план —", font=font("onest_extrabold.ttf", 82), fill=INK)
    d.text((72, 345), "перед", font=font("onest_extrabold.ttf", 82), fill=INK)
    d.text((72, 430), "глазами.", font=font("onest_extrabold.ttf", 82), fill=BLUE)

    body = font("onest_regular.ttf", 25)
    lines = wrap(
        "Сетка на 2–4 недели, виджет на главный экран и события из Google Календаря.",
        body, 450, d,
    )
    y = 548
    for line in lines:
        d.text((77, y), line, font=body, fill=MUTED)
        y += 35

    features = [
        "Рабочая неделя — 5 дней в календаре",
        "Виджет на главный экран",
        "События на 1–3 недели — на выбор",
        "Google Календарь · тёмная тема",
    ]
    fy = y + 28
    for feat in features:
        draw_check(d, 92, fy + 14)
        d.text((120, fy), feat, font=font("onest_semibold.ttf", 22), fill=NAVY)
        fy += 45

    rounded_pill(canvas, (76, 902, 420, 990), "#4F8BFF", "#2459D7")
    d = ImageDraw.Draw(canvas)
    d.text((100, 946), "Установите BSplan", font=font("onest_bold.ttf", 28), fill="#FFFFFF", anchor="lm")
    d.line((373, 946, 394, 946), fill="#FFFFFF", width=5)
    d.line((384, 936, 395, 946, 384, 956), fill="#FFFFFF", width=5, joint="curve")
    d.text((79, 1008), "Android 8.0+  ·  версия 1.0.0", font=font("onest_regular.ttf", 21), fill="#8097BA")

    d.line((76, 1250, 430, 1250), fill=(32, 66, 123), width=2)
    d.text((76, 1268), "Ваш план. Всегда перед глазами.", font=font("onest_semibold.ttf", 24), fill=NAVY)

    app = Image.open(QA / "app-calendar-2w5d-dark.png").convert("RGBA").resize((430, 932), Image.Resampling.LANCZOS)
    paste_rounded(canvas, app, (576, 142), 44, shadow_alpha=180, shadow_blur=46, shadow_offset=(0, 26),
                  outline=(45, 65, 107, 210))

    # The lower inset is the opened day: a dark bottom sheet with the list
    # of that day's events.
    day_sheet = Image.open(QA / "day-sheet-dark.png").convert("RGBA").crop((0, 642, 720, 1560))
    day_sheet = day_sheet.resize((330, 421), Image.Resampling.LANCZOS)
    paste_rounded(canvas, day_sheet, (470, 906), 24, shadow_alpha=190, shadow_blur=38, shadow_offset=(0, 24),
                  outline=(44, 65, 108, 200))

    out = DIST / "bsplan-promo-dark.png"
    canvas.convert("RGB").save(out, optimize=True)
    print(out, out.stat().st_size)


def make_widget_home() -> None:
    canvas = make_background("widget")
    d = header(canvas, "Рабочая неделя · 5 дней")

    draw_tracked(d, (77, 230), "ВИДЖЕТ НА ГЛАВНЫЙ ЭКРАН", font("onest_extrabold.ttf", 20), BLUE, 3)
    d.text((72, 262), "2 недели.", font=font("onest_extrabold.ttf", 80), fill=INK)
    d.text((72, 346), "5 дней.", font=font("onest_extrabold.ttf", 80), fill=BLUE)
    d.text((72, 430), "Всё видно.", font=font("onest_extrabold.ttf", 80), fill=INK)

    body = font("onest_regular.ttf", 25)
    lines = wrap(
        "Только будни на одном экране: крупная сетка, события из Google Календаря и быстрый переход в нужный день.",
        body, 445, d,
    )
    y = 548
    for line in lines:
        d.text((77, y), line, font=body, fill=MUTED)
        y += 35

    features = [
        "10 дней на одном экране",
        "Рабочая неделя, без выходных",
        "События из Google Календаря",
        "Обновляется вместе с календарём",
    ]
    fy = y + 28
    for feat in features:
        draw_check(d, 92, fy + 14)
        d.text((120, fy), feat, font=font("onest_semibold.ttf", 22), fill=NAVY)
        fy += 45

    rounded_pill(canvas, (76, 902, 420, 990), "#4F8BFF", "#2459D7")
    d = ImageDraw.Draw(canvas)
    d.text((100, 946), "Установите BSplan", font=font("onest_bold.ttf", 28), fill="#FFFFFF", anchor="lm")
    d.line((373, 946, 394, 946), fill="#FFFFFF", width=5)
    d.line((384, 936, 395, 946, 384, 956), fill="#FFFFFF", width=5, joint="curve")
    d.text((79, 1008), "Android 8.0+  ·  версия 1.0.0", font=font("onest_regular.ttf", 21), fill="#8097BA")

    d.line((76, 1250, 430, 1250), fill=(32, 66, 123), width=2)
    d.text((76, 1268), "BSplan · всегда перед глазами", font=font("onest_semibold.ttf", 24), fill=NAVY)

    widget = Image.open(QA / "widget-calendar-2w5d-dark.png").convert("RGBA").resize((500, 1000), Image.Resampling.LANCZOS)
    paste_rounded(canvas, widget, (548, 236), 36, shadow_alpha=190, shadow_blur=50, shadow_offset=(0, 28),
                  outline=(49, 72, 120, 210))

    out = DIST / "bsplan-widget-home.png"
    canvas.convert("RGB").save(out, optimize=True)
    print(out, out.stat().st_size)


if __name__ == "__main__":
    DIST.mkdir(exist_ok=True)
    make_dark_promo()
    make_widget_home()
