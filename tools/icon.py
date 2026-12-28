"""Draws the icon, a gauge in dots: docs/brand/icon.svg and the app's drawables. usage: icon.py (from the root)"""
from math import hypot

N = 18
C = (N - 1) / 2
dots = set()
for y in range(N):
    for x in range(N):
        dx, dy = x - C, y - C
        if 6.8 <= hypot(dx, dy) < 9 and not (dy > 0 and abs(dx) < dy):
            dots.add((x, y))
# The needle, from the hub to the upper right, two dots thick.
for i in range(5):
    for d in ((0, 0), (1, 0), (0, 1), (1, 1)):
        dots.add((8 + i + d[0], 9 - i + d[1]))


def path(scale, left, top):
    """Runs of dots as one path."""
    out = []
    for y in range(N):
        x = 0
        while x < N:
            w = 0
            while (x + w, y) in dots:
                w += 1
            if w:
                out.append(f"M{left + x * scale:g},{top + y * scale:g}h{w * scale:g}v{scale:g}h{-w * scale:g}z")
            x += w + 1
    return "".join(out)


def vector(size, scale, color):
    at = (size - N * scale) / 2
    # The gauge is open below, so its middle lies higher.
    return f'''<!-- Made by tools/icon.py. -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="{size}dp" android:height="{size}dp" android:viewportWidth="{size}" android:viewportHeight="{size}">
    <path android:fillColor="{color}" android:pathData="{path(scale, at, at + scale)}" />
</vector>
'''


svg = f'''<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 25 25" shape-rendering="crispEdges">
<path fill="#7c8589" d="M1,1h24v24h-24z"/><path fill="#fff" d="M0,0h24v24h-24z"/><path fill="#000" d="M1,1h22v22h-22z"/>
<path fill="#fff" d="{path(1, 3, 4)}"/>
</svg>
'''
if __name__ == "__main__":
    open("docs/brand/icon.svg", "w").write(svg)
    res = "app/src/main/res/drawable/"
    open(res + "ic_launcher_foreground.xml", "w").write(vector(108, 3, "#FFFFFFFF"))
    open(res + "ic_gauge.xml", "w").write(vector(24, 1, "#FFFFFFFF"))
