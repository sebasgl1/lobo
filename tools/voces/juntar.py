"""
Copia la toma escogida de cada línea (según elegidas.txt, descargado desde revisar.html) a la carpeta
"elegidas", con el nombre final que usa la app. Uso: python juntar.py
"""
import os, shutil
os.makedirs("elegidas", exist_ok=True)
ok = falta = 0
for line in open("elegidas.txt", encoding="utf-8"):
    parts = line.rstrip("\n").split("\t")
    if len(parts) < 2 or not parts[1] or parts[1] == "R":
        falta += 1; continue
    lid, t = parts
    src = next((f for f in os.listdir("voces") if f.startswith(f"{lid}_t{t}.")), None)
    if not src: falta += 1; continue
    shutil.copy(os.path.join("voces", src), os.path.join("elegidas", lid + os.path.splitext(src)[1]))
    ok += 1
print(f"{ok} copiadas a la carpeta 'elegidas' · {falta} sin escoger o por repetir")
