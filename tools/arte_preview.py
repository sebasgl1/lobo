"""Genera tools/arte_roles.html para ver las ilustraciones de los roles (las mismas que dibuja Art.kt)."""
import json, pathlib
here = pathlib.Path(__file__).parent
art = json.loads((here / "arte_roles.json").read_text(encoding="utf-8"))
color = {"LOBO": "#FF5A5A", "ALDEANO": "#5FD39A", "VIDENTE": "#B18CFF", "DOCTOR": "#5EC8FF", "CAZADOR": "#FFB04D",
         "TESTIGO": "#F2C230", "SABOTEADOR": "#FF5A5A", "BUFON": "#F2C230"}
fill = {"fg": "#F2E6B8", "dk": "#0E1020", "mo": "rgba(242,230,184,.22)"}
out = ['<html><body style="background:#0E1020;color:#eee;font-family:sans-serif;display:flex;flex-wrap:wrap;gap:24px;padding:24px">']
for role, parts in art.items():
    if role.startswith("_"): continue
    c = color[role]
    svg = [f'<svg width="160" height="160" viewBox="0 0 100 100"><defs><radialGradient id="g{role}"><stop offset="0" stop-color="{c}" stop-opacity=".45"/><stop offset="1" stop-color="#0E1020" stop-opacity="1"/></radialGradient></defs>',
           f'<circle cx="50" cy="50" r="48" fill="url(#g{role})" stroke="{c}" stroke-width="2.5"/>']
    for p in parts:
        col = c if p["k"] == "ac" else fill[p["k"]]
        if "s" in p: svg.append(f'<path d="{p["d"]}" fill="none" stroke="{col}" stroke-width="{p["s"]}" stroke-linecap="round" stroke-linejoin="round"/>')
        else: svg.append(f'<path d="{p["d"]}" fill="{col}"/>')
    svg.append("</svg>")
    out.append(f'<div style="text-align:center">{"".join(svg)}<br>{role}<br>' + "".join(svg).replace('width="160" height="160"', 'width="40" height="40"') + "</div>")
out.append("</body></html>")
(here / "arte_roles.html").write_text("\n".join(out), encoding="utf-8")
print("ok")

# También genera el código para la app (Art.kt lo usa)
kind = {"fg": "Tone.FG", "mo": "Tone.MOON", "ac": "Tone.ACCENT", "dk": "Tone.DARK"}
kt = ["package io.github.sebasgl1.lobo", "",
      "// Generado por tools/arte_preview.py desde tools/arte_roles.json: no editar a mano.", "",
      "internal object RoleArtData {",
      "    enum class Tone { FG, MOON, ACCENT, DARK }",
      "    class Part(val tone: Tone, val d: String, val stroke: Float = 0f)",
      "    val parts: Map<Role, List<Part>> = mapOf("]
for role, parts in art.items():
    if role.startswith("_"): continue
    items = ", ".join(f'Part({kind[p["k"]]}, "{p["d"]}"' + (f', {float(p["s"])}f' if "s" in p else "") + ")" for p in parts)
    kt.append(f"        Role.{role} to listOf({items}),")
kt += ["    )", "}", ""]
(here.parent / "app/src/main/java/io/github/sebasgl1/lobo/RoleArtData.kt").write_text("\n".join(kt), encoding="utf-8")
