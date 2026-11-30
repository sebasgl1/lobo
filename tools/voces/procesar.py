"""
Prepara las voces elegidas para la app: recorta silencios del inicio y del final, iguala el volumen
(loudness EBU R128), agrega fundidos cortos y guarda OGG Vorbis mono.
Uso: python3 procesar.py <carpeta_entrada> <carpeta_salida> [semitonos] [tempo]
"""
import os, subprocess, sys

src, dst = sys.argv[1], sys.argv[2]
semis = float(sys.argv[3]) if len(sys.argv) > 3 else 0.0
tempo = float(sys.argv[4]) if len(sys.argv) > 4 else 1.0
os.makedirs(dst, exist_ok=True)
SR = 24000

for f in sorted(os.listdir(src)):
    if not f.endswith((".flac", ".wav")):
        continue
    name = os.path.splitext(f)[0]
    chain = [
        "highpass=f=40",
        # quita silencio al inicio, luego invierte y repite para el final
        "silenceremove=start_periods=1:start_threshold=-45dB:start_silence=0.02",
        "areverse",
        "silenceremove=start_periods=1:start_threshold=-45dB:start_silence=0.05",
        "afade=t=in:d=0.04",  # fundido de salida (el audio está invertido aquí)
        "areverse",
    ]
    if semis:
        ratio = 2 ** (semis / 12)
        chain += [f"asetrate={SR * ratio:.0f}", f"aresample={SR}", f"atempo={1 / ratio:.5f}"]
    if tempo != 1.0:
        chain.append(f"atempo={tempo}")
    chain += [
        "loudnorm=I=-18:TP=-1.5:LRA=11",
        f"aresample={SR}",
        "afade=t=in:d=0.01",
        "apad=pad_dur=0.06",
    ]
    out = os.path.join(dst, name + ".ogg")
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", os.path.join(src, f), "-af", ",".join(chain),
                    "-ac", "1", "-ar", str(SR), "-c:a", "libvorbis", "-q:a", "4", out], check=True)
print("listo")
