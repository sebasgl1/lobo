"""
Para nombres que la voz pronuncia mal sueltos: los dice dentro de una frase ("Su nombre es… Ányi.").
Con contexto la voz suele pronunciarlos mejor. Guarda las frases completas en la carpeta voces_contexto/;
después Claude recorta el nombre del final y deja las tomas en voces/ para revisarlas.

Uso (con ComfyUI abierto):  python tomas_contexto.py
"""
import json, os, random, sys, uuid
from generar_voces import api, find_nodes, run_one

TOMAS = 8
FRASES = {
    "n_angie": ["Su nombre es… Ányi.", "Su nombre es… Anlli.", "Le dicen… Ányi.", "Le dicen… Anlli."],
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
    os.makedirs("voces_contexto", exist_ok=True)
    client = str(uuid.uuid4())
    log = open(os.path.join("voces_contexto", "textos.txt"), "a", encoding="utf-8")
    for lid, frases in FRASES.items():
        hechas = [f for f in os.listdir("voces_contexto") if f.startswith(lid + "_c")]
        sig = max([int(f[len(lid) + 2:].split(".")[0]) for f in hechas] or [0]) + 1
        for k in range(TOMAS):
            n = sig + k
            texto = frases[k % len(frases)]
            try:
                data, ext = run_one(srv, wf, refs, texto, random.randint(1, 2**31 - 1), f"lobo_voces/{lid}_c{n}", client)
                open(os.path.join("voces_contexto", f"{lid}_c{n}{ext}"), "wb").write(data)
                log.write(f"{lid}_c{n}\t{texto}\n"); log.flush()
                print(f"  ✓ {lid}_c{n}  ({texto})")
            except Exception as e:
                print(f"  ✗ {lid}_c{n}: {e}")
    print("Listo. Avísale a Claude para que recorte los nombres.")


if __name__ == "__main__":
    main()
