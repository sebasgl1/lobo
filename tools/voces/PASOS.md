# Voces del narrador de Lobo con ComfyUI (Chatterbox)

## 1. Instalar la extensión
1. Abre ComfyUI → **Manager** → **Custom Nodes Manager** → busca **TTS Audio Suite** (de diodiogod) → **Install**.
2. Reinicia ComfyUI. La primera vez que uses Chatterbox se descargan los modelos solos (unos GB).

## 2. Grabar la voz de referencia (10–15 s)
- Tu voz o la de alguien que te dé permiso. Lugar silencioso, celular a un palmo, sin música.
- Lee lento, grave y con misterio, como narrador:
  > "Cae la noche sobre el pueblo. Las puertas se cierran, el fuego se apaga… y en algún lugar del bosque, algo despierta. Que nadie confíe en nadie."
- Guárdalo como WAV o MP3 y ponlo en `ComfyUI/input/` (o grábalo con el nodo 🎙️ Voice Capture).

## 3. Armar el flujo en ComfyUI
Nodos (doble clic en el lienzo y escribe el nombre):
1. **Load Audio** → tu grabación.
2. **⚙ ChatterBox Official 23-Lang Engine** → idioma **Spanish / es** (si ofrece un modelo de español latinoamericano, escógelo).
   Ajustes para narrador dramático: exaggeration **0.6–0.7**, cfg_weight **0.3–0.4**, temperature **0.8**.
3. **🎤 TTS Text** → conecta el motor (TTS_engine) y tu audio a la entrada de voz (narrator/reference voice).
   Texto de prueba: *"Lobos, abran los ojos."* → **Run**. Ajusta hasta que te guste.
4. **Save Audio** conectado a la salida de audio de 🎤 TTS Text.

## 4. Exportar el flujo para el programa
1. En 🎤 TTS Text cambia el texto por exactamente: `TEXTO_AQUI`
2. Menú **Workflow → Export (API)** (si no aparece: Settings → activa "Dev mode") → guárdalo como `workflow_api.json` en esta carpeta.

## 5. Generar todo
Con ComfyUI abierto, en esta carpeta:
```
python generar_voces.py --ids intro_1,lobos_abrir,n_pipe      (prueba rápida)
python generar_voces.py                                         (todo: ~1.100 audios)
```
- Usa el Python de ComfyUI si quieres (`python_embeded\python.exe generar_voces.py` en la versión portable). No instala nada.
- Muestra cuánto falta. Si lo cierras, al volver a correrlo sigue donde iba.
- Para agregar nombres de tus amigos: añade filas al final de `guion.csv`, por ejemplo `nombre,n_kathe,Kathe.,nombre solo`.

## 6. Escoger las mejores tomas
1. Abre `revisar.html` en Chrome → **Abrir la carpeta "voces"**.
2. Espacio = escuchar la siguiente toma · 1/2/3 = escoger · R = ninguna sirve.
3. **Descargar elegidas.txt** → ponlo en esta carpeta → `python juntar.py` → queda la carpeta `elegidas/`.
4. Las que marcaste para repetir: `python generar_voces.py --tomas 4 --ids ...` (la página te da el comando).

## 7. Pasarme las voces
Dime en qué carpeta quedó `elegidas/` (con la app de escritorio conectada la tomo yo), o comprímela y adjúntala.
Yo las recorto, igualo el volumen, las paso a OGG y armo el narrador en la app.
