"""Builds the device pictures of the project page (README.md) from the app's own renders.

Renders first:  ./gradlew -p preview :desktopApp:showcaseSnapshot
Then:           python3 docs/readme/make_images.py

The renders use an invented plan (made-up clubs, "Kanal 1" to "Kanal 6"), so the pictures show no crest, league or
station brand. Output: docs/readme/{hero,mac,phones}.jpg
"""

from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter

ROOT = Path(__file__).resolve().parents[2]
SHOTS = ROOT / "preview/desktopApp/build/showcase"
OUT = Path(__file__).resolve().parent

BACKGROUND = (7, 9, 13)
ACCENT = (31, 157, 228)  # focus blue of the app
LIVE = (255, 91, 99)


def backdrop(size, glows):
    """Near-black canvas with soft coloured light, the app's own palette."""
    base = Image.new("RGB", size, BACKGROUND)
    for (x, y), radius, colour, strength in glows:
        layer = Image.new("L", size, 0)
        ImageDraw.Draw(layer).ellipse((x - radius, y - radius, x + radius, y + radius), fill=int(255 * strength))
        layer = layer.filter(ImageFilter.GaussianBlur(radius * 0.6))
        base = Image.composite(Image.new("RGB", size, colour), base, layer)
    return base


def rounded(image, radius):
    mask = Image.new("L", image.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, image.width - 1, image.height - 1), radius, fill=255)
    out = image.convert("RGBA")
    out.putalpha(mask)
    return out


def device(screen, bezel, radius, border=(52, 52, 55)):
    """A screen inside a dark rim with a hairline edge."""
    w, h = screen.width + 2 * bezel, screen.height + 2 * bezel
    body = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    draw = ImageDraw.Draw(body)
    draw.rounded_rectangle((0, 0, w - 1, h - 1), radius, fill=(16, 16, 18, 255), outline=border, width=3)
    body.alpha_composite(rounded(screen, max(radius - bezel, 4)), (bezel, bezel))
    return body


def place(canvas, item, xy, shadow=40, opacity=170):
    """Pastes [item] with a soft shadow below it."""
    x, y = xy
    shade = Image.new("L", canvas.size, 0)
    shape = item.getchannel("A").point(lambda a: opacity if a else 0)
    shade.paste(shape, (x, y + shadow // 2))
    shade = shade.filter(ImageFilter.GaussianBlur(shadow))
    canvas.paste(Image.new("RGB", canvas.size, (0, 0, 0)), (0, 0), shade)
    canvas.paste(item, (x, y), item)


def scaled(name, width=None, height=None):
    image = Image.open(SHOTS / name).convert("RGB")
    if width:
        height = round(image.height * width / image.width)
    else:
        width = round(image.width * height / image.height)
    return image.resize((width, height), Image.LANCZOS)


def mac_window(name, width):
    """The Mac render in a window: rounded corners and the three window buttons in the title bar."""
    shot = Image.open(SHOTS / name).convert("RGB")
    draw = ImageDraw.Draw(shot)
    # The render leaves 76 dp for the window buttons; they sit 20 pt from the left, 20 pt apart, 12 pt wide (@2x).
    for i, colour in enumerate([(255, 95, 87), (254, 188, 46), (40, 200, 64)]):
        cx, cy, r = 52 + i * 40, 52, 12
        draw.ellipse((cx - r, cy - r, cx + r, cy + r), fill=colour)
    shot = shot.resize((width, round(shot.height * width / shot.width)), Image.LANCZOS)
    window = rounded(shot, 22)
    ImageDraw.Draw(window).rounded_rectangle((0, 0, window.width - 1, window.height - 1), 22, outline=(70, 70, 74), width=2)
    return window


def save(image, name):
    image.save(OUT / name, quality=88, optimize=True, progressive=True, subsampling=0)
    print(f"wrote {name} {image.size[0]}x{image.size[1]} {(OUT / name).stat().st_size // 1024} KB")


def hero():
    canvas = backdrop((2400, 1300), [((820, 420), 700, ACCENT, 0.22), ((2050, 1050), 420, LIVE, 0.10)])
    tv = device(scaled("tv-home.png", width=1720), bezel=16, radius=22)
    place(canvas, tv, (120, 110), shadow=50)
    phone = device(scaled("phone-home.png", height=980), bezel=16, radius=62)
    place(canvas, phone, (2400 - 140 - phone.width, 250), shadow=50, opacity=200)
    save(canvas, "hero.jpg")


def mac():
    canvas = backdrop((2400, 1500), [((1200, 650), 900, ACCENT, 0.18)])
    back = mac_window("mac-schedule.png", 1600)
    place(canvas, back, (120, 110), shadow=40, opacity=120)
    front = mac_window("mac-playback.png", 1680)
    place(canvas, front, (2400 - 120 - front.width, 1500 - 110 - front.height), shadow=60, opacity=210)
    save(canvas, "mac.jpg")


def phones():
    canvas = backdrop((2400, 1300), [((1200, 650), 800, ACCENT, 0.16)])
    names = ["phone-schedule.png", "phone-home.png", "phone-playback.png"]
    heights = [1000, 1100, 1000]
    items = [device(scaled(n, height=h), bezel=14, radius=58) for n, h in zip(names, heights)]
    gap = 90
    x = (canvas.width - sum(i.width for i in items) - gap * 2) // 2
    for item in items:
        place(canvas, item, (x, (canvas.height - item.height) // 2), shadow=45, opacity=190)
        x += item.width + gap
    save(canvas, "phones.jpg")


if __name__ == "__main__":
    hero()
    mac()
    phones()
