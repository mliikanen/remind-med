#!/usr/bin/env python3
"""Draws the made-up labels that the `fake` app's ScriptedCamera "takes photos" of. Everything on them is invented, except for
the pack numbers, which are in the medicine register. Needs Pillow and the Noto Sans Mono and Liberation Sans fonts.
"""
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter, ImageFont

LABELS = Path(__file__).parent.parent / "androidApp/src/fake/assets/labels"
PAPER, INK, BACKGROUND = (250, 250, 246), (30, 30, 34), (70, 72, 80)
SIZE = (1600, 1200)


def font(size, name="NotoSansMono-Regular.ttf"):
    return ImageFont.truetype(name, size)


def sideways(image, place, lines):
    """Text that runs up along the sticker's edge."""
    strip = Image.new("RGB", (560, 40 * len(lines)), PAPER)
    for i, line in enumerate(lines):
        ImageDraw.Draw(strip).text((0, 40 * i), line, INK, font(27))
    image.paste(strip.rotate(90, expand=True), place)


def sticker(number, instructions, ingredient, pack):
    image = Image.new("RGB", (1300, 620), PAPER)
    draw = ImageDraw.Draw(image)
    sideways(image, (20, 30), ["Esimerkkikatu 1 A 2", "00000 MALLILA", "Määrääjä: E. ESIMERKKI"])
    draw.text((170, 30), f"{number} MALLI MAIJA MARIA", INK, font(44))
    for i, line in enumerate(instructions):
        draw.text((170, 88 + 64 * i), line, INK, font(54))
    draw.text((170, 480), f"{ingredient}   Käs:AB  Tark:", INK, font(25))
    draw.text((170, 530), "010127 AB eRes:00000000 Ost:000000", INK, font(25))
    sideways(image, (1160, 30), [f"{pack}", "Hinta: 0,00"])
    return photo(image, 3)


def package(name, number):
    image = Image.new("RGB", (1300, 700), (236, 240, 250))
    draw = ImageDraw.Draw(image)
    draw.text((80, 90), name, (20, 50, 130), font(110, "LiberationSans-Bold.ttf"))
    draw.text((80, 250), "tabletti, kalvopäällysteinen", INK, font(54, "LiberationSans-Regular.ttf"))
    draw.text((80, 560), f"Vnr {number}", INK, font(44, "LiberationSans-Regular.ttf"))
    return photo(image, -4)


def photo(label, degrees):
    """On a table, a little askew."""
    image = Image.new("RGB", SIZE, BACKGROUND)
    turned = label.convert("RGBA").rotate(degrees, expand=True, resample=Image.BICUBIC)
    image.paste(turned, ((SIZE[0] - turned.width) // 2, (SIZE[1] - turned.height) // 2), turned)
    return image


def main():
    LABELS.mkdir(parents=True, exist_ok=True)
    first = sticker("16 30 48", ["1 tabletti aamulla", "ja 2 tablettia illalla", "10 päivän ajan."], "Kefaleksiini", "KEFALEX 500 mg")
    pictures = {
        "sticker": first,
        "new sticker": sticker("16 30 48", ["1 tabletti 3 kertaa", "päivässä."], "Kefaleksiini", "KEFALEX 500 mg"),
        "package": package("Kefalex 500 mg", "16 30 48"),
        "blurred": first.filter(ImageFilter.GaussianBlur(28)),
    }
    for name, picture in pictures.items():
        picture.save(LABELS / f"{name}.jpg", quality=80)


if __name__ == "__main__":
    main()
