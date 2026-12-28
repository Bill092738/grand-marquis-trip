"""Makes the font of the app, app/src/main/res/font/dots.ttf. Needs fonttools and skia-pathops.

usage: dots.py Jersey10-Regular.ttf fusion-pixel-12px-proportional-zh_hans.ttf dots.ttf

Latin from Jersey 10 (https://github.com/scfried/soft-type-jersey), all else from Fusion Pixel 12px
(https://github.com/TakWolf/fusion-pixel-font), on one grid of 12 dots to the em. Chinese is made
half a dot bolder, to go with the Latin.
"""
import sys

import pathops
from fontTools import subset
from fontTools.pens.transformPen import TransformPen
from fontTools.pens.ttGlyphPen import TTGlyphPen
from fontTools.ttLib import TTFont

DOT = 100  # Font units per dot.
JERSEY_DOT = 75
BOLD = 50


def box(pen, x0, y0, x1, y1):
    pen.moveTo((x0 * DOT, y0 * DOT))
    for x, y in ((x0, y1), (x1, y1), (x1, y0)):
        pen.lineTo((x * DOT, y * DOT))
    pen.closePath()


def drawn(draw):
    """The glyph of what [draw] draws, without overlaps."""
    path = pathops.Path()
    draw(path.getPen())
    path.simplify(fix_winding=True)
    pen = TTGlyphPen(None)
    path.draw(pen)
    return pen.glyph()


def main(jersey, fusion, out, bold=BOLD):
    font, latin = TTFont(fusion), TTFont(jersey)
    simplified = {ord(bytes([a, b]).decode("gb2312", "ignore") or " ") for a in range(0xA1, 0xF8) for b in range(0xA1, 0xFF)}
    symbols = {ord(c) for c in "▲▼●·–—…“”‘’+×÷±°→←"}
    options = subset.Options()
    options.layout_features = []
    options.name_IDs = ["*"]
    options.hinting = False
    s = subset.Subsetter(options)
    s.populate(unicodes=[u for u in font.getBestCmap() if u < 0x180 or u in simplified | symbols])
    s.subset(font)

    cmap, glyphs, widths = font.getBestCmap(), font["glyf"], font["hmtx"]
    source = font.getGlyphSet()
    new = {}
    for u, name in cmap.items():
        if 0x3400 <= u < 0xA000:
            def twice(pen, name=name):
                source[name].draw(pen)
                source[name].draw(TransformPen(pen, (1, 0, 0, 1, bold, 0)))
            new[name] = (drawn(twice), widths[name][0])

    from_latin, own = latin.getGlyphSet(), latin.getBestCmap()
    scale = DOT / JERSEY_DOT
    for u, name in cmap.items():
        if u in own and (u < 0x180 or 0x2010 <= u < 0x2030):
            advance = round(latin["hmtx"][own[u]][0] * scale)
            shift = 0
            if chr(u) in "0123456789":
                # All as wide as the widest, so that nothing moves as they change.
                shift = (8 * DOT - advance) // DOT // 2 * DOT
                advance = 8 * DOT
            new[name] = (drawn(lambda pen: from_latin[own[u]].draw(TransformPen(pen, (scale, 0, 0, scale, shift, 0)))), advance)
    for char, advance, boxes in (
        ("±", 7, [(2, 4, 4, 10), (0, 6, 6, 8), (0, 0, 6, 2)]),
        ("●", 7, [(1, 2, 5, 8), (0, 3, 6, 7)]),
        ("▲", 13, [(5 - i, 8 - 2 * i, 7 + i, 10 - 2 * i) for i in range(5)]),
        ("▼", 13, [(5 - i, 2 * i, 7 + i, 2 + 2 * i) for i in range(5)]),
        ("←", 13, [(i, 4 - i, i + 1, 6 + i) for i in range(5)] + [(5, 4, 12, 6)]),
    ):
        if ord(char) not in cmap:
            raise SystemExit(char + " is missing")
        new[cmap[ord(char)]] = (drawn(lambda pen: [box(pen, *b) for b in boxes]), advance * DOT)
    for name, (glyph, advance) in new.items():
        glyphs[name] = glyph
        glyph.recalcBounds(glyphs)
        widths[name] = (advance, getattr(glyph, "xMin", 0))

    # Tight lines: 11 dots above the baseline and 3 below.
    up, down = 11 * DOT, 3 * DOT
    font["hhea"].ascent, font["hhea"].descent, font["hhea"].lineGap = up, -down, 0
    os2 = font["OS/2"]
    os2.sTypoAscender, os2.sTypoDescender, os2.sTypoLineGap, os2.usWinAscent, os2.usWinDescent = up, -down, 0, up, down
    for r in font["name"].names:
        if r.nameID in (1, 3, 4, 6, 16):
            r.string = "TripDots" if r.nameID == 6 else "Trip Dots"
    font.save(out)


if __name__ == "__main__":
    main(*sys.argv[1:4], *map(int, sys.argv[4:]))
