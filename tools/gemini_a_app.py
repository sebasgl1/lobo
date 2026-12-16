"""Recorta las ilustraciones de Gemini (tools/gemini/rol_*.png) al círculo de la luna + brillo y las deja
en app/src/main/res/drawable-nodpi/rol_*.webp (384 px), que es lo que usa RoleArt."""
import pathlib
import numpy as np
from PIL import Image

here = pathlib.Path(__file__).parent
out = here.parent / "app/src/main/res/drawable-nodpi"
for f in sorted((here / "gemini").glob("rol_*.png")):
    im = Image.open(f).convert("RGB")
    a = np.asarray(im).astype(int)
    cream = (a[..., 0] > 205) & (a[..., 1] > 195) & (a[..., 2] > 150)
    ys, xs = np.nonzero(cream)
    cx, cy = (xs.min() + xs.max()) / 2, (ys.min() + ys.max()) / 2
    r = max(xs.max() - xs.min(), ys.max() - ys.min()) / 2 * 1.32
    box = tuple(int(round(v)) for v in (cx - r, cy - r, cx + r, cy + r))
    small = im.crop(box).resize((384, 384), Image.LANCZOS)
    dst = out / (f.stem + ".webp")
    small.save(dst, "WEBP", quality=88, method=6)
    print(f.stem, "luna", int(cx), int(cy), int(r / 1.32), "->", dst.stat().st_size // 1024, "KB")
