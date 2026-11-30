"""
Hace más tomas de algunos nombres, probando varias formas de escribirlos (para que la voz los pronuncie bien).
Las tomas nuevas se guardan en voces/ con el siguiente número libre (n_angie_t7, n_angie_t8…), sin borrar las de antes.

Uso (con ComfyUI abierto):  python mas_tomas.py
Para cambiar nombres, escrituras o cantidad, edita la lista NOMBRES de abajo.
"""
import json, os, random, sys, uuid
from generar_voces import api, find_nodes, run_one

TOMAS = 6
# id del nombre → formas de escribirlo (se reparten entre las tomas)
NOMBRES = {
    "n_kathe": ["Káte.", "Kathe.", "Cáte."],
    "n_angie": ["Ányi.", "Anyi.", "Ánlli."],
}


def servidor():
    for port in (8000, 8188):
        try:
            api(f"http://127.0.0.1:{port}", "/system_stats")
            return f"http://127.0.0.1:{port}"
        except Exception:
            pass
    sys.exit("No encuentro ComfyUI abierto (probé los puertos 8000 y 8188).")


def main():
    srv = servidor()
    wf = json.load(open("workflow_api.json", encoding="utf-8"))
    refs = find_nodes(wf)
    os.makedirs("voces", exist_ok=True)
    client = str(uuid.uuid4())
    log = open("mas_tomas.txt", "a", encoding="utf-8")
    for lid, formas in NOMBRES.items():
        hechas = [f for f in os.listdir("voces") if f.startswith(lid + "_t")]
        sig = max([int(f[len(lid) + 2:].split(".")[0]) for f in hechas] or [0]) + 1
        for k in range(TOMAS):
            t = sig + k
            texto = formas[k % len(formas)]
            try:
                data, ext = run_one(srv, wf, refs, texto, random.randint(1, 2**31 - 1), f"lobo_voces/{lid}_t{t}", client)
                open(os.path.join("voces", f"{lid}_t{t}{ext}"), "wb").write(data)
                log.write(f"{lid}_t{t}\t{texto}\n"); log.flush()
                print(f"  ✓ {lid}_t{t}  ({texto})")
            except Exception as e:
                print(f"  ✗ {lid}_t{t}: {e}")
    print("Listo. Abre revisar.html y escoge (las tomas nuevas aparecen como 7, 8, 9…).")


if __name__ == "__main__":
    main()
