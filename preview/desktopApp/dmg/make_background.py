"""Draws the Mac installer window (DMG) and the pictures of its first-launch steps.

  python3 make_background.py OUT_DIR           background.png + background@2x.png (760 × 660) and settings-link.png
  python3 make_background.py --readme OUT_DIR  mac-install-light.png and mac-install-dark.png for the project page

The two macOS screens of the first launch (the "nicht geöffnet" alert and the row in Datenschutz & Sicherheit)
are drawn after macOS 26, in the light and the dark appearance. The DMG window always uses the light one: Finder
draws the icon labels in dark text on a window with a background picture and cannot swap the picture with the
appearance. Icon centres used by make-dmg.sh: app (190, 140), Programme (570, 140), Sicherheit öffnen (470, 404).
"""

import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter, ImageFont

W, H = 760, 660
S = 2  # drawn at @2x

SF = Path("/System/Library/Fonts/SFNS.ttf")  # the macOS system font, so the screens look like the real ones
ARIMO = Path(__file__).resolve().parents[2] / "shared/src/commonMain/composeResources/font"
WEIGHT = {"regular": 400, "medium": 510, "semibold": 590, "bold": 700}
ARIMO_FILE = {"regular": "regular", "medium": "medium", "semibold": "bold", "bold": "bold"}

INK = (29, 29, 31)
MUTED = (104, 104, 110)
LINE = (226, 228, 233)
BLUE = (31, 157, 228)  # the app's accent, for the step numbers and the arrow

ALERT_TITLE = "„Edels Gute App“ nicht geöffnet"
ALERT_BODY = ("Apple konnte nicht überprüfen, ob „Edels Gute App“ frei von Schadsoftware ist, die deinen Mac "
              "beschädigen oder deine Privatsphäre verletzen kann.")
ROW_TEXT = "„Edels Gute App“ wurde blockiert, um deinen Mac zu schützen."
ROW_NOTE = ALERT_BODY

LIGHT = {
    "caption": (29, 29, 31), "ink": (29, 29, 31), "muted": (128, 128, 134),
    "alert": (242, 242, 245), "alert_edge": (214, 214, 219), "shadow": 70,
    "help": (225, 225, 229), "help_ink": (84, 84, 90),
    "accent": (0, 122, 255), "button": (222, 222, 227), "button_ink": (29, 29, 31),
    "window": (235, 235, 239), "row": (255, 255, 255), "row_edge": (224, 224, 229), "divider": (228, 228, 233),
}
DARK = {
    "caption": (230, 237, 243), "ink": (240, 240, 245), "muted": (150, 150, 158),
    "alert": (46, 46, 52), "alert_edge": (78, 78, 85), "shadow": 150,
    "help": (72, 72, 79), "help_ink": (226, 226, 231),
    "accent": (48, 130, 246), "button": (70, 70, 77), "button_ink": (245, 245, 247),
    "window": (31, 31, 36), "row": (43, 43, 49), "row_edge": (52, 52, 58), "divider": (64, 64, 70),
}

_fonts = {}


def font(weight, size):
    key = (weight, size)
    if key not in _fonts:
        if SF.exists():
            f = ImageFont.truetype(str(SF), round(size * S))
            f.set_variation_by_axes([100, min(max(size, 17), 96), 400, WEIGHT[weight]])
        else:
            f = ImageFont.truetype(str(ARIMO / f"arimo_{ARIMO_FILE[weight]}.ttf"), round(size * S))
        _fonts[key] = f
    return _fonts[key]


def p(*values):
    return tuple(v * S for v in values)


def write(draw, x, y, parts, size=13, fill=INK):
    """One line made of (text, weight) parts."""
    for text, weight in parts:
        f = font(weight, size)
        draw.text(p(x, y), text, font=f, fill=fill)
        x += draw.textlength(text, font=f) / S
    return x


def width_of(text, weight, size):
    return ImageDraw.Draw(Image.new("RGB", (1, 1))).textlength(text, font=font(weight, size)) / S


def wrap(text, weight, size, width):
    lines, line = [], ""
    for word in text.split():
        trial = f"{line} {word}".strip()
        if not line or width_of(trial, weight, size) <= width:
            line = trial
        else:
            lines.append(line)
            line = word
    return lines + [line]


def paragraph(draw, x, y, lines, weight, size, leading, fill):
    for i, line in enumerate(lines):
        draw.text(p(x, y + i * leading), line, font=font(weight, size), fill=fill)


def capsule(draw, box, label, fill, ink, size=11.5):
    x1, y1, x2, y2 = box
    draw.rounded_rectangle(p(*box), radius=(y2 - y1) / 2 * S, fill=fill)
    draw.text(p((x1 + x2) / 2, (y1 + y2) / 2), label, font=font("medium", size), fill=ink, anchor="mm")


def badge(draw, cx, cy, number):
    r = 11
    draw.ellipse(p(cx - r, cy - r, cx + r, cy + r), fill=BLUE)
    draw.text(p(cx, cy + 0.5), str(number), font=font("bold", 13), fill="white", anchor="mm")


def cursor(draw, x, y):
    """A mouse pointer whose tip sits at (x, y)."""
    shape = [(0, 0), (0, 16), (4.2, 12.2), (7.2, 19), (9.8, 17.9), (6.9, 11.3), (12.2, 11.3)]
    draw.polygon([p(x + dx, y + dy) for dx, dy in shape], fill=(12, 12, 12), outline="white", width=int(1.5 * S))


def arrow(draw, x1, x2, y):
    draw.rounded_rectangle(p(x1, y - 3, x2 - 14, y + 3), radius=3 * S, fill=BLUE)
    draw.polygon([p(x2 - 20, y - 12), p(x2, y), p(x2 - 20, y + 12)], fill=BLUE)


def shadowed(layer, strength, blur=12, dy=5):
    """The layer on a larger transparent canvas with a soft drop shadow; returns it and the padding in points."""
    pad = blur * 3
    out = Image.new("RGBA", (layer.width + 2 * pad * S, layer.height + 2 * pad * S), (0, 0, 0, 0))
    shadow = Image.new("RGBA", layer.size, (0, 0, 0, 0))
    shadow.putalpha(layer.getchannel("A").point(lambda a: a * strength // 255))
    out.paste(shadow, (pad * S, (pad + dy) * S))
    out = out.filter(ImageFilter.GaussianBlur(blur * S))
    out.alpha_composite(layer, (pad * S, pad * S))
    return out, pad


def place(image, layer, x, y, strength):
    """Pastes the layer with its shadow so that its own top left corner lands on (x, y)."""
    canvas, pad = shadowed(layer, strength)
    image.alpha_composite(canvas, (int((x - pad) * S), int((y - pad) * S)))


def shield_icon(draw, x, y, s):
    """The alert's icon: a silver house with a dial and a yellow warning sign (schematic)."""
    k = lambda fx, fy: (x + s * fx, y + s * fy)
    house = [k(.5, .04), k(.96, .44), k(.86, .44), k(.86, .93), k(.14, .93), k(.14, .44), k(.04, .44)]
    draw.polygon([p(*pt) for pt in house], fill=(198, 201, 207), outline=(128, 132, 140), width=S)
    cx, cy = k(.5, .63)
    for r, fill in ((.21, (96, 100, 108)), (.15, (222, 224, 228)), (.05, (96, 100, 108))):
        draw.ellipse(p(cx - s * r, cy - s * r, cx + s * r, cy + s * r), fill=fill)
    tri = [k(.79, .5), k(1.02, .98), k(.56, .98)]
    draw.polygon([p(*pt) for pt in tri], fill=(255, 202, 40), outline="white", width=int(1.5 * S))
    draw.text(p(*k(.79, .81)), "!", font=font("bold", s * .3), fill=(30, 30, 30), anchor="mm")


def alert(t, w):
    """The "nicht geöffnet" alert. Returns the picture and the centre of its "Fertig" button."""
    body = wrap(ALERT_BODY, "regular", 11, w - 40)
    title_y, body_y = 80, 101
    buttons_y = body_y + len(body) * 14.5 + 12
    h = buttons_y + 26 + 8 + 26 + 18
    image = Image.new("RGBA", (round(w * S), round(h * S)), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    draw.rounded_rectangle((0, 0, w * S - 1, h * S - 1), radius=26 * S, fill=t["alert"], outline=t["alert_edge"], width=S)
    shield_icon(draw, 20, 18, 50)
    draw.ellipse(p(w - 38, 18, w - 14, 42), fill=t["help"])
    draw.text(p(w - 26, 30), "?", font=font("medium", 14), fill=t["help_ink"], anchor="mm")
    draw.text(p(20, title_y), ALERT_TITLE, font=font("bold", 12.5), fill=t["ink"])
    paragraph(draw, 20, body_y, body, "regular", 11, 14.5, t["ink"])
    capsule(draw, (16, buttons_y, w - 16, buttons_y + 26), "In den Papierkorb legen", t["accent"], "white")
    capsule(draw, (16, buttons_y + 34, w - 16, buttons_y + 60), "Fertig", t["button"], t["button_ink"])
    return image, (w / 2, buttons_y + 47)


def settings_row(t, w, header=True):
    """The row in Datenschutz & Sicherheit. Returns the picture and the centre of its "Dennoch öffnen" button."""
    pad = 10
    label = "Dennoch öffnen"
    button_w = width_of(label, "medium", 11.5) + 26
    x1, x2 = pad, w - pad
    text = wrap(ROW_TEXT, "regular", 11.5, (x2 - x1) - 28 - button_w - 14)
    note = wrap(ROW_NOTE, "regular", 10, (x2 - x1) - 28)
    y1 = pad + (24 if header else 0)
    text_y = y1 + 12
    divider_y = text_y + max(len(text) * 15, 26) + 9
    note_y = divider_y + 9
    y2 = note_y + len(note) * 13 + 10
    h = y2 + pad
    image = Image.new("RGBA", (round(w * S), round(h * S)), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    draw.rounded_rectangle((0, 0, w * S - 1, h * S - 1), radius=14 * S, fill=t["window"])
    if header:
        draw.text(p(x1 + 4, pad + 4), "Sicherheit", font=font("bold", 11.5), fill=t["ink"])
    draw.rounded_rectangle(p(x1, y1, x2, y2), radius=10 * S, fill=t["row"], outline=t["row_edge"], width=S)
    paragraph(draw, x1 + 14, text_y, text, "regular", 11.5, 15, t["ink"])
    button = (x2 - 12 - button_w, text_y - 3, x2 - 12, text_y + 21)
    capsule(draw, button, label, t["button"], t["ink"])
    draw.line(p(x1 + 14, divider_y, x2 - 14, divider_y), fill=t["divider"], width=S)
    paragraph(draw, x1 + 14, note_y, note, "regular", 10, 13, t["muted"])
    return image, ((button[0] + button[2]) / 2, (button[1] + button[3]) / 2)


def background():
    image = Image.new("RGBA", (W * S, H * S), (248, 249, 251, 255))
    glow = Image.new("L", image.size, 0)
    ImageDraw.Draw(glow).ellipse(p(-160, -220, 440, 250), fill=70)
    glow = glow.filter(ImageFilter.GaussianBlur(90 * S))
    image = Image.composite(Image.new("RGBA", image.size, (214, 234, 250, 255)), image, glow)
    draw = ImageDraw.Draw(image)

    draw.text(p(36, 22), "Edels Gute App installieren", font=font("bold", 19), fill=INK)

    # Step 1: drag the app onto Programme (icons at y = 140, placed by make-dmg.sh).
    badge(draw, 300, 104, 1)
    write(draw, 317, 95.5, [("In „Programme“ ziehen", "semibold")])
    arrow(draw, 262, 498, 140)

    # The card with the two first-launch steps.
    draw.rounded_rectangle(p(24, 236, W - 24, H - 16), radius=16 * S, fill="white", outline=LINE, width=S)
    write(draw, 44, 252, [("Beim ersten Start", "bold")], size=15)
    write(draw, 44, 274, [("Nur einmal nötig, weil macOS die App noch nicht kennt. Danach startet sie ganz normal.",
                           "regular")], size=12, fill=MUTED)
    draw.line(p(380, 306, 380, H - 34), fill=LINE, width=S)

    # Step 2: the alert, closed with "Fertig".
    badge(draw, 58, 324, 2)
    write(draw, 78, 316, [("App in „Programme“ öffnen.", "regular")])
    write(draw, 78, 334, [("Bei der Warnung auf ", "regular"), ("Fertig", "semibold"), (" klicken.", "regular")])
    dialog, done = alert(LIGHT, 240)
    left = 202 - 120
    place(image, dialog, left, 364, LIGHT["shadow"])
    draw = ImageDraw.Draw(image)
    cursor(draw, left + done[0] + 34, 364 + done[1] + 2)

    # Step 3: the "Sicherheit öffnen" link (an icon placed by make-dmg.sh), then "Dennoch öffnen".
    badge(draw, 414, 324, 3)
    write(draw, 434, 316, [("Doppelklick auf ", "regular"), ("Sicherheit öffnen", "semibold"), (".", "regular")])
    write(draw, 434, 334, [("Ganz unten ", "regular"), ("Dennoch öffnen", "semibold"), (" klicken.", "regular")])
    write(draw, 528, 386, [("Öffnet die Einstellungen", "regular")], size=11.5, fill=MUTED)
    write(draw, 528, 402, [("an der richtigen Stelle.", "regular")], size=11.5, fill=MUTED)
    row, button = settings_row(LIGHT, 328, header=False)
    place(image, row, 394, 482, 40)
    draw = ImageDraw.Draw(image)
    cursor(draw, 394 + button[0] + 50, 482 + button[1] + 3)
    return image.convert("RGB")


def readme_picture(t):
    """Steps 2 and 3 side by side on a transparent canvas, for the project page."""
    dialog, done = alert(t, 260)
    row, button = settings_row(t, 400)
    h = 52 + max(dialog.height, row.height) / S + 34
    image = Image.new("RGBA", (W * S, round(h * S)), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    badge(draw, 30, 20, 2)
    write(draw, 48, 11.5, [("Warnung mit ", "regular"), ("Fertig", "semibold"), (" schließen", "regular")],
          fill=t["caption"])
    badge(draw, 344, 20, 3)
    write(draw, 362, 11.5, [("Sicherheit: ", "regular"), ("Dennoch öffnen", "semibold")], fill=t["caption"])
    place(image, dialog, 30, 52, t["shadow"])
    place(image, row, 340, 52, t["shadow"] // 2)
    draw = ImageDraw.Draw(image)
    cursor(draw, 30 + done[0] + 40, 52 + done[1] + 2)
    cursor(draw, 340 + button[0] + 50, 52 + button[1] + 3)
    return image


def settings_link_icon():
    """1024 px icon of the "Sicherheit öffnen" link: a white shield with a tick on the app's blue."""
    n = 1024
    image = Image.new("RGBA", (n, n), (0, 0, 0, 0))
    shadow = Image.new("RGBA", (n, n), (0, 0, 0, 0))
    ImageDraw.Draw(shadow).rounded_rectangle((100, 116, 924, 940), radius=185, fill=(0, 0, 0, 80))
    image.alpha_composite(shadow.filter(ImageFilter.GaussianBlur(18)))
    top, bottom = (72, 184, 246), (17, 104, 210)
    gradient = Image.new("RGBA", (1, n))
    for y in range(n):
        f = y / (n - 1)
        gradient.putpixel((0, y), tuple(round(a + (b - a) * f) for a, b in zip(top, bottom)) + (255,))
    mask = Image.new("L", (n, n), 0)
    ImageDraw.Draw(mask).rounded_rectangle((100, 100, 924, 924), radius=185, fill=255)
    image.paste(gradient.resize((n, n)), (0, 0), mask)

    def quad(a, c, b, steps=24):
        return [((1 - t) ** 2 * a[0] + 2 * (1 - t) * t * c[0] + t ** 2 * b[0],
                 (1 - t) ** 2 * a[1] + 2 * (1 - t) * t * c[1] + t ** 2 * b[1]) for t in (i / steps for i in range(steps + 1))]

    left = quad((512, 246), (430, 300), (318, 312)) + quad((318, 520), (326, 704), (512, 806))
    shield = left + [(n - x, y) for x, y in reversed(left)]
    draw = ImageDraw.Draw(image)
    draw.polygon(shield, fill="white")
    tick = [(418, 540), (488, 610), (618, 462)]
    draw.line(tick, fill=(22, 116, 220), width=62, joint="curve")
    for x, y in (tick[0], tick[-1]):
        draw.ellipse((x - 31, y - 31, x + 31, y + 31), fill=(22, 116, 220))
    return image


if __name__ == "__main__":
    if sys.argv[1] == "--readme":
        out = Path(sys.argv[2])
        out.mkdir(parents=True, exist_ok=True)
        for name, theme in (("light", LIGHT), ("dark", DARK)):
            readme_picture(theme).save(out / f"mac-install-{name}.png", optimize=True)
        print(f"wrote {out}/mac-install-light.png and mac-install-dark.png")
    else:
        out = Path(sys.argv[1])
        out.mkdir(parents=True, exist_ok=True)
        big = background()
        big.save(out / "background@2x.png")
        big.resize((W, H), Image.LANCZOS).save(out / "background.png")
        settings_link_icon().save(out / "settings-link.png")
        print(f"wrote {out}/background.png, background@2x.png and settings-link.png")
