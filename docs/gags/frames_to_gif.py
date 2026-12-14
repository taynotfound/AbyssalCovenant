# Baut die README-GIFs aus echten Robolectric-Bildern (FeatureShotsTest → app/build/gag-frames/<reihe>/NN.png).
# Aufruf: python3 docs/gags/frames_to_gif.py <ordner mit gag-frames> [zielordner]
# Schneidet das Band mit den Figuren aus,
# verkleinert auf die halbe Größe und schreibt je Reihe ein GIF mit 12 Bildern pro Sekunde.
import os, sys
from PIL import Image

BANDS = {'bestiarium': (0.26, 0.74)}
src = sys.argv[1]
dst = sys.argv[2] if len(sys.argv) > 2 else os.path.dirname(os.path.abspath(__file__))
for row in sorted(os.listdir(src)):
    d = os.path.join(src, row)
    files = sorted(f for f in os.listdir(d) if f.endswith('.png'))
    if not files: continue
    frames = [Image.open(os.path.join(d, f)).convert('RGB') for f in files]
    # Band mit den Figuren: die Bilder sind um die Figurenreihe zentriert, Köpfe fliegen nach oben
    W, H = frames[0].size
    top, bottom = BANDS.get(row, (0.17, 0.74))
    box = (30, int(H * top), W - 30, int(H * bottom))
    out = [f.crop(box) for f in frames]
    out = [f.resize((f.width // 2, f.height // 2), Image.NEAREST) for f in out]
    # Eine gemeinsame Palette für alle Bilder, damit nichts flackert
    sample = out[::4]
    mosaic = Image.new('RGB', (out[0].width, out[0].height * len(sample)))
    for n, f in enumerate(sample): mosaic.paste(f, (0, n * out[0].height))
    ref = mosaic.quantize(colors=255, method=Image.MAXCOVERAGE)
    pal = [f.quantize(palette=ref, dither=Image.Dither.NONE) for f in out]
    pal[0].save(os.path.join(dst, row + '.gif'), save_all=True, append_images=pal[1:], duration=83, loop=0, optimize=True)
    print(row, box, out[0].size)
