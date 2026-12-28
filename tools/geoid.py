#!/usr/bin/env python3
"""Makes app/src/main/assets/geoid.bin: EGM96 (NGA, public domain) in whole metres at every whole degree.

    curl -O https://download.osgeo.org/proj/vdatum/egm96_15/egm96_15.gtx
    python3 tools/geoid.py egm96_15.gtx app/src/main/assets/geoid.bin
"""
import struct
import sys
from array import array

data = open(sys.argv[1], "rb").read()
south, west, dlat, dlon = struct.unpack(">4d", data[:32])
rows, columns = struct.unpack(">2i", data[32:40])
assert (south, west, dlat, dlon, rows, columns) == (-90, -180, 0.25, 0.25, 721, 1440)
heights = array("f", data[40:])
if sys.byteorder == "little":
    heights.byteswap()
out = bytes(round(heights[r * columns + c]) & 255 for r in range(0, rows, 4) for c in range(0, columns, 4))
open(sys.argv[2], "wb").write(out)
