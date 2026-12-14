"""Draw the static player artwork matching the animated one-eye DJ avatar."""
from pathlib import Path
import math
import struct
import zlib

size = 256
pixels = bytearray()
for y in range(size):
    pixels.append(0)
    for x in range(size):
        t = (x + y) / (size * 2)
        color = (int(155 - 130 * t), int(98 - 68 * t), int(244 - 176 * t))
        u, v = x / size, y / size
        dx, dy = max(abs(u - .5) - .14, 0), max(abs(v - .51) - .11, 0)
        if math.hypot(dx, dy) < .23:
            color = (23, 37, 53)
        if ((u - .5) / .16) ** 2 + ((v - .4) / .105) ** 2 < 1:
            color = (199, 255, 188)
        if math.hypot(u - .5, v - .4) < .055:
            color = (23, 37, 53)
        if math.hypot(u - .52, v - .38) < .018:
            color = (255, 255, 255)
        if .37 <= u <= .63 and abs(v - (.63 + .065 * (1 - ((u - .5) / .13) ** 2))) < .016:
            color = (199, 255, 188)
        pixels.extend(color)

def chunk(kind, data):
    return struct.pack('>I', len(data)) + kind + data + struct.pack('>I', zlib.crc32(kind + data))

data = b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>2I5B', size, size, 8, 2, 0, 0, 0))
data += chunk(b'IDAT', zlib.compress(bytes(pixels))) + chunk(b'IEND', b'')
target = Path(__file__).resolve().parents[1] / 'composeApp/src/commonMain/composeResources/files/dj/cover.png'
target.write_bytes(data)
