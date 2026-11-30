"""
Genera todas las voces del narrador de Lobo usando tu ComfyUI (que debe estar abierto).

Usa la API de ComfyUI: carga tu flujo de trabajo exportado en formato API (workflow_api.json), cambia el
texto y la semilla para cada frase del guion, lo ejecuta y descarga el audio resultante.
Solo usa la librería estándar de Python: córrelo con el mismo Python de ComfyUI (o cualquier Python 3).

Antes de exportar el flujo, en el nodo de texto (🎤 TTS Text) escribe exactamente:  TEXTO_AQUI

Uso:
  python generar_voces.py                      → genera todo (3 tomas por frase, 2 por nombre)
  python generar_voces.py --solo frases        → solo las frases
  python generar_voces.py --solo nombres       → solo los nombres
  python generar_voces.py --amigos             → solo los nombres de amigos.txt (3 tomas)
  python generar_voces.py --ids intro_1,amanecer --tomas 5   → repetir algunas
  python generar_voces.py --servidor http://127.0.0.1:8000

Si lo cierras, al volver a correrlo sigue donde iba (no repite lo que ya existe en la carpeta voces/).
"""
import argparse, csv, json, os, random, sys, time, urllib.parse, urllib.request, uuid, copy

PLACEHOLDER = "TEXTO_AQUI"


def api(server, path, data=None):
    req = urllib.request.Request(server + path, data=json.dumps(data).encode() if data is not None else None,
                                 headers={"Content-Type": "application/json"})
    with urllib.request.urlopen(req, timeout=60) as r:
        body = r.read()
    return json.loads(body) if body[:1] in (b"{", b"[") else body


def find_nodes(wf):
    """Encuentra el nodo con el texto TEXTO_AQUI, los campos de semilla y el nodo que guarda el audio."""
    text_ref = None
    seeds = []
    save = None
    for nid, node in wf.items():
        ins = node.get("inputs", {})
        for k, v in ins.items():
            if isinstance(v, str) and v.strip() == PLACEHOLDER:
                text_ref = (nid, k)
            if k in ("seed", "noise_seed") and isinstance(v, (int, float)):
                seeds.append((nid, k))
        if "filename_prefix" in ins:
            save = nid
    if text_ref is None:
        sys.exit(f"No encontré el texto {PLACEHOLDER} en el flujo. Escríbelo en el nodo de texto y vuelve a exportar en formato API.")
    if save is None:
        sys.exit("No encontré un nodo para guardar el audio (Save Audio). Agrégalo al final del flujo y vuelve a exportar.")
    if not seeds:
        print("Aviso: el flujo no tiene semilla; las tomas pueden salir iguales.")
    return text_ref, seeds, save


def run_one(server, wf, refs, text, seed, prefix, client_id):
    (tn, tk), seeds, save = refs
    w = copy.deepcopy(wf)
    w[tn]["inputs"][tk] = text
    for sn, sk in seeds:
        w[sn]["inputs"][sk] = seed
    w[save]["inputs"]["filename_prefix"] = prefix
    pid = api(server, "/prompt", {"prompt": w, "client_id": client_id})["prompt_id"]
    t0 = time.time()
    while True:
        time.sleep(0.4)
        h = api(server, f"/history/{pid}")
        if pid in h:
            entry = h[pid]
            st = entry.get("status", {})
            if st.get("status_str") == "error":
                raise RuntimeError("ComfyUI dio un error: " + json.dumps(st.get("messages", ""))[:400])
            for out in entry.get("outputs", {}).values():
                for key in ("audio", "audios"):
                    for a in out.get(key, []):
                        q = urllib.parse.urlencode({"filename": a["filename"], "subfolder": a.get("subfolder", ""),
                                                    "type": a.get("type", "output")})
                        return api(server, "/view?" + q), os.path.splitext(a["filename"])[1]
            if entry.get("status", {}).get("completed"):
                raise RuntimeError("Terminó pero no produjo audio. ¿El nodo Save Audio está conectado?")
        if time.time() - t0 > 600:
            raise RuntimeError("Tardó más de 10 minutos.")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--servidor", help="por defecto busca ComfyUI en los puertos 8000 (Desktop) y 8188")
    ap.add_argument("--flujo", default="workflow_api.json")
    ap.add_argument("--guion", default="guion.csv")
    ap.add_argument("--salida", default="voces")
    ap.add_argument("--solo", choices=["frases", "nombres"])
    ap.add_argument("--ids", help="ids separados por coma")
    ap.add_argument("--amigos", action="store_true", help="solo los nombres de amigos.txt (3 tomas de cada uno)")
    ap.add_argument("--tomas", type=int, help="tomas por línea (por defecto 3 frases, 2 nombres)")
    a = ap.parse_args()

    if not a.servidor:
        for port in (8000, 8188):
            try:
                api(f"http://127.0.0.1:{port}", "/system_stats")
                a.servidor = f"http://127.0.0.1:{port}"
                break
            except Exception:
                pass
        if not a.servidor:
            sys.exit("No encuentro ComfyUI abierto (probé los puertos 8000 y 8188). Ábrelo o usa --servidor.")
        print("ComfyUI encontrado en", a.servidor)
    wf = json.load(open(a.flujo, encoding="utf-8"))
    if "nodes" in wf and "links" in wf:
        sys.exit("Ese archivo es el flujo normal, no el de API. En ComfyUI usa Workflow → Export (API).")
    refs = find_nodes(wf)
    rows = list(csv.DictReader(open(a.guion, encoding="utf-8")))
    if a.solo:
        rows = [r for r in rows if r["tipo"] == a.solo[:-1]]
    if a.amigos:
        want = set(open("amigos.txt", encoding="utf-8").read().split())
        rows = [r for r in rows if r["id"] in want]
        a.tomas = a.tomas or 3
    if a.ids:
        want = set(a.ids.split(","))
        rows = [r for r in rows if r["id"] in want]
    os.makedirs(a.salida, exist_ok=True)
    jobs = []
    for r in rows:
        n = a.tomas or (3 if r["tipo"] == "frase" else 2)
        for t in range(1, n + 1):
            jobs.append((r, t))
    client = str(uuid.uuid4())
    done = 0; t_start = time.time(); errores = 0
    print(f"{len(jobs)} audios por generar → carpeta {a.salida}/")
    for r, t in jobs:
        base = f"{r['id']}_t{t}"
        if any(f.startswith(base + ".") for f in os.listdir(a.salida)):
            done += 1
            continue
        seed = random.randint(1, 2**31 - 1)
        try:
            data, ext = run_one(a.servidor, wf, refs, r["texto"], seed, f"lobo_voces/{base}", client)
            open(os.path.join(a.salida, base + ext), "wb").write(data)
        except Exception as e:
            errores += 1
            print(f"  ✗ {base}: {e}")
            if errores >= 5 and done == 0:
                sys.exit("Fallaron los primeros intentos: revisa que el flujo funcione en ComfyUI con el botón Run.")
            continue
        done += 1
        el = time.time() - t_start
        rest = (len(jobs) - done) * el / max(1, done)
        print(f"  ✓ {done}/{len(jobs)}  {base}  ·  faltan ~{int(rest // 60)} min", flush=True)
    print(f"Listo: {done} audios, {errores} errores. Abre revisar.html para escoger las mejores tomas.")


if __name__ == "__main__":
    main()
