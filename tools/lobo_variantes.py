"""
Taller del lobo: dibuja variantes de la ilustración del Lobo y las muestra a 3 tamaños
(160 px = pantalla de rol, 64 px = lista del final, 26 px = etiqueta) en tools/lobo_variantes.html.

Flujo: anatomía -> variantes -> galería a 3 tamaños -> rúbrica -> pulir -> elegir -> integrar (arte_roles.json).

Rúbrica (1 a 5 cada una):
  1. Se lee como LOBO (no perro, gato, gallo) en 1 segundo.
  2. Se entiende a 26 px.
  3. Coherente con los otros medallones (plano, color luna + acento).
  4. Composición: llena el círculo sin salirse raro, buen equilibrio.
  5. Bonito / con carácter (da un poco de miedo).
"""
import pathlib

# Tonos: fg = luna, sh = luna en sombra, mo = luna tenue, ac = rojo lobo, dk = fondo
TONE = {"fg": "#F2E6B8", "sh": "#C8B98C", "mo": "rgba(242,230,184,.22)", "ac": "#FF5A5A", "dk": "#0E1020"}

V = {}

# A · Cuerpo entero, sentado y aullando, con curvas
V["A_cuerpo"] = [
    ("mo", "M70 28 m-15 0 a15 15 0 1 0 30 0 a15 15 0 1 0 -30 0 Z"),
    ("fg", "M23 13 Q32 17 39 23 Q43 21 45 16 L50 6 L54 21 Q60 27 62 35 Q66 45 68 54 Q76 66 78 80 "
           "Q79 86 74 88 L36 88 L36 70 Q34 62 32 58 L27 56 L31 52 L27 48 L33 45 Q34 37 30 31 L21 22 L30 22 Z"),
    ("fg", "M72 86 Q86 88 84 76 Q90 84 86 90 Q80 93 70 90 Z"),
    ("dk", "M41 24 m-1.8 0 a1.8 1.8 0 1 0 3.6 0 a1.8 1.8 0 1 0 -3.6 0 Z"),
    ("dk1.4", "M45 87 Q47 77 45 70"),
]

# B · Busto aullando (cabeza grande, se corta en el borde del círculo)
V["B_busto"] = [
    ("mo", "M72 26 m-14 0 a14 14 0 1 0 28 0 a14 14 0 1 0 -28 0 Z"),
    ("fg", "M18 25 C26 25 34 28 41 32 C44 28 46 23 48 17 L56 6 L59 27 C65 33 70 43 72 54 "
           "L79 58 L74 62 L81 68 L76 72 C80 82 84 92 86 102 L26 102 C29 90 31 81 29 73 "
           "L22 69 L29 65 L22 59 L31 56 C33 50 33 44 29 38 L19 33 L31 30 Z"),
    ("dk", "M45 35 m-2.2 0 a2.2 2.2 0 1 0 4.4 0 a2.2 2.2 0 1 0 -4.4 0 Z"),
    ("sh", "M50 18 L55 10 L57 25 Z"),
]

# C · Busto low-poly (facetas en dos tonos)
N, S, E2, E1, E3, J, M, T, K, B1, C1, MID, L, R = (18, 25), (41, 31), (48, 17), (56, 6), (59, 27), (19, 33), (31, 30), (30, 42), (47, 40), (73, 56), (28, 74), (55, 70), (26, 102), (86, 102)
def tri(*p): return "M" + " L".join(f"{x} {y}" for x, y in p) + " Z"
V["C_lowpoly"] = [
    ("mo", "M72 26 m-14 0 a14 14 0 1 0 28 0 a14 14 0 1 0 -28 0 Z"),
    ("fg", tri(N, S, M)), ("sh", tri(M, S, K)), ("fg", tri(J, M, T)), ("sh", tri(M, K, T)),
    ("fg", tri(S, E2, K)), ("fg", tri(E2, E1, E3)), ("sh", tri(E2, E3, K)), ("fg", tri(E3, B1, K)),
    ("fg", tri(T, K, MID)), ("sh", tri(K, B1, MID)), ("sh", tri(T, MID, C1)),
    ("fg", tri(MID, B1, R)), ("fg", tri(C1, MID, L)), ("sh", tri(L, MID, R)),
    ("dk", "M44 33 m-2 0 a2 2 0 1 0 4 0 a2 2 0 1 0 -4 0 Z"),
]

# D · Cara de frente (icono clásico), ojos rojos
V["D_cara"] = [
    ("fg", "M50 84 L41 76 L33 72 L27 62 L19 59 L25 51 L23 40 L20 16 L37 31 Q50 26 63 31 L80 16 "
           "L77 40 L75 51 L81 59 L73 62 L67 72 L59 76 Z"),
    ("sh", "M25 24 L34 33 L28 40 Z"), ("sh", "M75 24 L66 33 L72 40 Z"),
    ("sh", "M50 84 L41 76 L44 66 L50 62 L56 66 L59 76 Z"),
    ("ac", "M32 49 Q39 43 45 49 Q39 52 32 49 Z"), ("ac", "M68 49 Q61 43 55 49 Q61 52 68 49 Z"),
    ("dk", "M39 49 m-1.6 0 a1.6 1.6 0 1 0 3.2 0 a1.6 1.6 0 1 0 -3.2 0 Z"),
    ("dk", "M61 49 m-1.6 0 a1.6 1.6 0 1 0 3.2 0 a1.6 1.6 0 1 0 -3.2 0 Z"),
    ("dk", "M44 63 Q50 59 56 63 Q50 69 44 63 Z"),
    ("dk1.6", "M36 42 L45 46 M64 42 L55 46"),
    ("dk1.4", "M50 68 L50 72 M44 74 Q50 78 56 74"),
]


# ---- Ronda 2: pulir ----
import math, re

def xform(d, rot_deg, scale, dx, dy):
    """Gira, escala y mueve un path con comandos absolutos (M L C Q Z): así se dibuja el perfil
    horizontal (fácil) y se inclina hacia arriba para que aúlle."""
    a = math.radians(rot_deg); c, s_ = math.cos(a), math.sin(a)
    out = []
    for tok in re.findall(r"[MLCQZ]|-?\d+(?:\.\d+)?", d):
        out.append(tok)
    res, nums = [], []
    def flush():
        for i in range(0, len(nums), 2):
            x, y = nums[i], nums[i + 1]
            X = (x * c - y * s_) * scale + dx; Y = (x * s_ + y * c) * scale + dy
            res.append(f"{X:.1f} {Y:.1f}")
        nums.clear()
    for tok in out:
        if tok in "MLCQZ":
            flush(); res.append(tok)
        else:
            nums.append(float(tok))
    flush()
    return " ".join(res)

# Perfil local mirando a la izquierda: nariz en (0,0). El cuello baja en la dirección (0.64, 0.77)
HEAD = ("M 0 0 C 0 -4 3 -6 7 -6 L 24 -10 C 28 -11 31 -14 34 -17 L 41 -34 L 47 -15 "
        "C 52 -12 56 -8 58 -2 L 66 6 L 63 10 L 72 16 L 69 20 L 80 26 L 103 52 L 81 72 "
        "L 66 60 L 70 54 L 60 50 L 63 44 L 52 40 L 44 30 Q 38 22 36 18 Q 32 12 26 10 "
        "L 11 9 Q 7 9 5 6 C 2 5 0 3 0 0 Z")
EAR_IN = "M 38 -18 L 41 -29 L 45 -16 Z"
RUFF = "M 58 -2 L 66 6 L 63 10 L 72 16 L 69 20 L 80 26 L 103 52 L 90 60 L 80 40 L 70 30 L 60 14 Z"
T = (40, 0.62, 22, 24)   # giro, escala, mover x, mover y
V["E_perfil"] = [
    ("mo", "M74 26 m-14 0 a14 14 0 1 0 28 0 a14 14 0 1 0 -28 0 Z"),
    ("fg", xform(HEAD, *T)),
    ("sh", xform(RUFF, *T)),
    ("sh", xform(EAR_IN, *T)),
    ("dk", xform("M 26 -6 L 31 -8 L 30 -5 Z", *T)),
    ("dk1.2", xform("M 7 6 L 20 7", *T)),
    ("dk", xform("M 0 0 C 0 -3 2 -4 4 -4 C 5 -2 4 1 2 2 C 1 2 0 1 0 0 Z", *T)),
]

V["D2_cara"] = [
    ("fg", "M50 86 L40 78 L32 73 L26 63 L17 60 L24 52 L22 41 L19 14 L37 30 Q50 25 63 30 L81 14 "
           "L78 41 L76 52 L83 60 L74 63 L68 73 L60 78 Z"),
    ("sh", "M24 22 L34 32 L27 40 Z"), ("sh", "M76 22 L66 32 L73 40 Z"),
    ("sh", "M41 32 Q50 29 59 32 L52 48 L50 50 L48 48 Z"),
    ("sh", "M44 54 L50 52 L56 54 L60 72 L50 82 L40 72 Z"),
    ("ac", "M30 46 L46 51 Q37 55 30 46 Z"), ("ac", "M70 46 L54 51 Q63 55 70 46 Z"),
    ("dk", "M39 50 m-1.5 0 a1.5 1.5 0 1 0 3 0 a1.5 1.5 0 1 0 -3 0 Z"),
    ("dk", "M61 50 m-1.5 0 a1.5 1.5 0 1 0 3 0 a1.5 1.5 0 1 0 -3 0 Z"),
    ("dk", "M44 70 Q50 66 56 70 Q50 76 44 70 Z"),
    ("dk1.3", "M50 75 L50 78 M45 81 L50 78 L55 81"),
]

# E2: misma cabeza, más grande y más inclinada; el cuello y el pecho se dibujan ya en la pantalla
HEAD2 = ("M 0 0 C 0 -4 3 -6 7 -6 L 24 -10 C 28 -11 31 -14 34 -17 L 41 -34 L 47 -15 "
         "C 52 -12 56 -8 58 -2 L 36 18 Q 32 12 26 10 L 11 9 Q 7 9 5 6 C 2 5 0 3 0 0 Z")
T2 = (50, 0.95, 16, 22)
V["E2_perfil"] = [
    ("mo", "M76 24 m-15 0 a15 15 0 1 0 30 0 a15 15 0 1 0 -30 0 Z"),
    ("fg", "M52.9 63 L60 64 L58 68 L66 70 L63 74 L71 78 Q76 88 78 100 L22 100 L24 92 L16 88 L22 84 Q18 72 24.9 59.2 Z"),
    ("sh", "M24.9 59.2 Q18 72 22 84 L16 88 L24 92 L22 100 L36 100 Q30 80 34 62 Z"),
    ("fg", xform(HEAD2, *T2)),
    ("sh", xform(EAR_IN, *T2)),
    ("dk", xform("M 26 -6 L 31 -8 L 30 -5 Z", *T2)),
    ("dk1.3", xform("M 7 6 L 20 7", *T2)),
    ("dk", xform("M 0 0 C 0 -3 2 -4 4 -4 C 5 -2 4 1 2 2 C 1 2 0 1 0 0 Z", *T2)),
]


def medal(parts, px, uid):
    s = [f'<svg width="{px}" height="{px}" viewBox="0 0 100 100">'
         f'<defs><radialGradient id="g{uid}"><stop offset="0" stop-color="#FF5A5A" stop-opacity=".45"/>'
         f'<stop offset="1" stop-color="#0E1020"/></radialGradient>'
         f'<clipPath id="c{uid}"><circle cx="50" cy="50" r="46"/></clipPath></defs>'
         f'<circle cx="50" cy="50" r="48" fill="url(#g{uid})"/><g clip-path="url(#c{uid})">']
    for tone, d in parts:
        if tone[:2] in TONE and len(tone) > 2:      # trazo: "dk1.4" = tono dk, grosor 1.4
            s.append(f'<path d="{d}" fill="none" stroke="{TONE[tone[:2]]}" stroke-width="{tone[2:]}" stroke-linecap="round"/>')
        else:
            s.append(f'<path d="{d}" fill="{TONE[tone]}"/>')
    s.append('</g><circle cx="50" cy="50" r="48" fill="none" stroke="#FF5A5A" stroke-width="2.5"/></svg>')
    return "".join(s)


if __name__ == "__main__":
    html = ['<html><body style="background:#0E1020;color:#ddd;font-family:sans-serif;padding:16px">']
    for i, (name, parts) in enumerate((k, v) for k, v in V.items() if k in ("E2_perfil", "D2_cara")):
        html.append(f'<div style="display:flex;flex-wrap:wrap;align-items:center;gap:10px;margin-bottom:14px">'
                    f'<b style="position:absolute">{name}</b>{medal(parts, 300, f"{i}a")}{medal(parts, 64, f"{i}b")}{medal(parts, 26, f"{i}c")}</div>')
    html.append("</body></html>")
    out = pathlib.Path(__file__).with_name("lobo_variantes.html")
    out.write_text("\n".join(html), encoding="utf-8")
    print(out)
