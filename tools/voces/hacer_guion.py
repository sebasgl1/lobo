# Genera guion.csv: todas las frases del narrador partidas en piezas que la app une (frase + nombre + frase)
import csv
F = []  # (id, texto, nota)
def f(i, t, nota=""): F.append((i, t, nota))

# --- Noche
f("intro_1", "Cae la noche sobre el pueblo. Todos, cierren los ojos. Mientras dure la noche, golpeen suavemente la mesa con los dedos.", "solemne, lento")
f("intro_2", "La noche vuelve a caer sobre el pueblo. Todos, cierren los ojos.", "solemne")
f("intro_3", "Se oculta el sol detrás de las montañas. Todos, cierren los ojos.", "solemne")
f("intro_4", "Otra noche más. El pueblo se va a dormir. Cierren los ojos.", "solemne")
f("intro_5", "La luna sale sobre el bosque. Todos, cierren los ojos.", "misterioso")
f("lobos_abrir_1", "Lobos, abran los ojos y reconózcanse.", "susurro intenso")
f("lobos_abrir", "Lobos, abran los ojos.", "susurro intenso")
f("lobos_tranquila_historia", "Esta noche no atacan. Escojan en silencio a quién incriminar, y uno de ustedes lo toca en el celular.", "susurro")
f("lobos_tranquila", "Esta noche no atacan. Cuando estén listos, uno de ustedes toca Listo.", "susurro")
f("lobos_historia", "Pónganse de acuerdo en silencio, y uno de ustedes toca en el celular a su víctima y a quién quieren incriminar.", "susurro amenazante")
f("lobos_normal", "Pónganse de acuerdo en silencio, y uno de ustedes toca en el celular a su víctima.", "susurro amenazante")
f("lobos_cerrar", "Lobos, cierren los ojos.", "firme")
f("doctor_abrir", "Doctor, abre los ojos. ¿A quién vas a proteger esta noche?", "cálido, misterioso")
f("doctor_cerrar", "Doctor, cierra los ojos.", "firme")
f("vidente_abrir", "Vidente, abre los ojos. ¿De quién quieres conocer la verdad?", "místico")
f("vidente_cerrar", "Vidente, cierra los ojos.", "firme")
f("testigo_abrir", "Testigo, abre los ojos. Mira el celular: esto es lo que viste esta noche.", "misterioso")
f("testigo_cerrar", "Testigo, cierra los ojos.", "firme")
f("amanecer", "El sol empieza a salir sobre el pueblo. Todos, abran los ojos.", "aliviado, luminoso")

# --- Amanecer (el nombre va en un audio aparte, después)
f("muerte_1", "El pueblo despierta… pero alguien no volvió a abrir los ojos.", "grave, termina en suspenso")
f("muerte_2", "Cantó el gallo, pero una casa quedó en silencio. Era la casa de…", "grave, suspenso")
f("muerte_3", "Amaneció… y faltaba alguien.", "grave, suspenso")
f("muerte_4", "Los lobos estuvieron de cacería. Esta noche cayó…", "grave, suspenso")
f("y", "y…", "unión entre dos nombres")
f("nadie_salvado", "Los lobos atacaron, pero el doctor llegó a tiempo. Esta noche nadie murió.", "aliviado")
f("nadie_tranquila", "Fue una noche tranquila. Nadie murió.", "tranquilo")
f("rol_secreto", "Su rol queda en secreto.", "misterioso")
for r, t in [("lobo", "Era un lobo."), ("aldeano", "Era un aldeano."), ("vidente", "Era la vidente."), ("doctor", "Era el doctor."),
             ("cazador", "Era el cazador."), ("testigo", "Era el testigo."), ("saboteador", "Era el saboteador."), ("bufon", "Era el bufón.")]:
    f(f"era_{r}", t, "revelación")

# --- Escena del crimen
places = ["junto al granero", "cerca del pozo", "en la plaza", "a la orilla del río", "detrás de la iglesia",
          "en el camino del molino", "junto al corral", "a la entrada del bosque"]
for i, p in enumerate(places):
    f(f"escena_muerto_{i}", f"Encontraron el cuerpo {p}.", "detective, grave")
    f(f"escena_salvado_{i}", f"Hubo un ataque {p}, pero alguien salvó a la víctima.", "detective")
    f(f"escena_ruidos_{i}", f"Anoche hubo ruidos extraños {p}.", "detective, misterioso")
f("escena_cerca", "Esa noche estuvieron cerca…", "detective, pausa al final")
acts = ["recogiendo leña", "buscando velas", "cerrando el corral", "paseando al perro", "sacando agua del pozo",
        "llevando pan a su casa", "arreglando una cerca", "buscando a su gato", "volviendo de la taberna",
        "recogiendo hierbas", "apagando una fogata", "guardando las herramientas"]
for i, a in enumerate(acts):
    f(f"act_{i}", f"{a}.", "enumeración, después de un nombre")
f("escena_final", "Al menos uno de ellos es lobo.", "grave, deja pensando")
f("discutir", "Ahora, el pueblo debe discutir.", "firme")

# --- Día
f("cazador", "era el cazador. Antes de morir, se lleva a alguien con él.", "después del nombre, dramático")
f("eliminado", "El pueblo ha decidido. Sale del pueblo…", "solemne, suspenso")
f("eliminado_bufon", "¡Y era el bufón! Eso era justo lo que quería.", "sorpresa, con gracia")
f("disparo", "El disparo del cazador alcanzó a…", "dramático, suspenso")
f("nadie_eliminado", "El pueblo no eliminó a nadie. Todos a dormir… y que tengan cuidado.", "inquietante")
f("tres", "Tres…", "cuenta regresiva")
f("dos", "Dos…", "cuenta regresiva")
f("uno", "Uno…", "cuenta regresiva")
f("senalen", "¡Señalen!", "fuerte, enérgico")
f("defensa", "tienes treinta segundos para defenderte.", "después del nombre, firme")
f("tiempo", "Se acabó el tiempo.", "firme")
f("ganan_lobos", "¡Ganan los lobos! El pueblo ha caído.", "épico, oscuro")
f("gana_pueblo", "¡Gana el pueblo! Ya no quedan lobos.", "épico, triunfal")
f("bufon_gano", "Y el bufón también ganó.", "con gracia")
f("esta_vivo", "¡Está vivo! ¡Está vivo!", "emocionado, exagerado")
f("prueba", "Hola. Esta noche yo seré su narrador. Que nadie haga trampa.", "presentación, con personalidad")

# --- Nombres comunes en Colombia (y apodos). Se dicen solos, con punto final.
nombres = """Alejandro Alejandra Andrés Andrea Ana Ángela Antonio Camilo Camila Carlos Carolina Catalina Cristian Daniel Daniela David
Diana Diego Esteban Felipe Fernando Gabriel Gabriela Juan Juana Julián Juliana Laura Luis Luisa Manuel Manuela María Mariana
Mateo Miguel Natalia Nicolás Óscar Pablo Paola Paula Pedro Ricardo Santiago Sara Sebastián Simón Sofía Tatiana Tomás Valentina
Valeria Verónica Víctor Alejo Adriana Alba Alberto Alexander Alexandra Alfonso Alicia Álvaro Amparo Ángel Antonia Arturo Beatriz
Bernardo Blanca Brayan Bryan Carmen Cecilia Claudia Clara Consuelo Cristina Dayana Deisy Diego Dora Edgar Edwin Elena Eliana Elkin
Emilio Emiliano Emilia Enrique Erika Ernesto Esperanza Estefanía Eduardo Fabián Fabio Federico Francisco Gloria Gonzalo Guillermo
Gustavo Héctor Hernán Hugo Humberto Ignacio Isabel Isabella Iván Jaime Javier Jennifer Jessica Jhon Jimena Jorge José Josefina
Johana Karen Katherine Kevin Leonardo Lina Liliana Lorena Lucía Lucas Luciana Luz Marcela Margarita Mario Marta Martín Martina
Mauricio Mercedes Milena Mónica Nancy Nathalia Norma Olga Orlando Patricia Rafael Ramiro Raúl Rodrigo Rosa Rubén Salomé Samuel
Sandra Sergio Silvia Sonia Stella Susana Teresa Vanessa Viviana Wilson Ximena Yolanda Yuliana Zoe Agustín Ariana Antonella Abril
Benjamín Bruno Dylan Emmanuel Gael Ian Isaac Jacobo Jerónimo Joaquín Josué Juan José Juan David Juan Pablo Juan Camilo Juan Esteban
Juan Felipe Juan Sebastián Luis Fernando Luis Carlos María José María Fernanda María Camila María Paula Ana María Ana Sofía Luisa Fernanda
Maximiliano Matías Thiago Salvador Valentino Vicente Allison Celeste Danna Elisa Florencia Gimena Helena Irene Isadora Jazmín
Lía Luna Maite Maya Miranda Mía Noa Olivia Regina Renata Romina Sabrina Samanta Victoria Violeta Ximena Yesenia Wendy Andrey
Albeiro Arley Didier Duván Fredy Giovanny Harold Jair Jairo Jhonatan Jonathan Yeison Wilmar Yamile Leidy Marleny Sorany Yuri
Alexis Alonso Aurelio Baltasar Caleb Damián Eliseo Elías Fidel Gerardo Germán Gilberto Horacio Jesús Julio León Lorenzo Marcos
Moisés Nelson Octavio Omar Rafael Reinaldo Roberto Rolando Saúl Teodoro Ulises Walter William Yesid Alix Amelia Bárbara Candelaria
Delfina Dolores Estela Fátima Graciela Inés Jacqueline Josefa Lourdes Magdalena Miriam Nubia Pilar Rocío Rosario Soledad Yaneth""".split()
# los nombres compuestos se arman desde las palabras sueltas del bloque: también agregamos algunos completos
compuestos = ["Juan José", "Juan David", "Juan Pablo", "Juan Camilo", "Juan Esteban", "Juan Felipe", "Juan Sebastián", "Juan Manuel",
              "Luis Fernando", "Luis Carlos", "Luis Miguel", "José Luis", "Jose Miguel", "María José", "María Fernanda", "María Camila",
              "María Paula", "Ana María", "Ana Sofía", "Luisa Fernanda", "María Alejandra", "María Antonia", "Miguel Ángel", "Jhon Fredy"]
apodos = """Pipe Kathe Cata Caro Sebas Santi Juancho Juanpa Juanca Juanes Mafe Majo Pao Dani Alejo Nico Tomi Mati Vale Sofi Isa Lau
Juli Mono Mona Toño Pacho Chepe Lucho Nacho Beto Tavo Fer Gabo Manu Moni Nati Cami Andre Mari Tati Pili Lu Gaby Sami Simón Dave
Coco Kike Quique Rafa Rodri Fede Edu Javi Ale Charly Jhony Leo Mau Max Migue Nando Oscarito Pancho Paco Pepe Richi Robert Rocky
Toti Tuto Chucho Memo Lalo Chalo Nena Negra Negro Flaca Flaco Gordo Gorda Mona Pelao Pelada Chino China Mello Mella Kari Lili
Vivi Yuli Yesi Jenny Johis Cris Fabi Juanchi Tefa Lore Luchi Mafer Majito Andre Viki Sol Luz Cielo Ali Agus Benja Emi Iani""".split()
seen = set(); N = []
for n in compuestos + nombres + apodos:
    k = n.lower()
    if k in seen: continue
    seen.add(k); N.append(n)
# Amigos de Sebastián: van al final del guion (los ids de antes no cambian) y se listan en amigos.txt
AMIGOS = ["Sebastián", "Sebas", "Adriana", "Adri", "Santiago", "Santi", "Caterine", "Kate", "Angie", "Lisette",
          "Pipe", "Felipe", "Andrés", "Dres", "Sara", "Sarita", "Osaris", "Dani", "Daniel", "José", "Sofía", "Sofi",
          "Samuel", "Samu", "Mariana", "Mari", "Juan Pablo", "Juanpis", "Juana", "Juanita",
          "Cadavid", "Cristian", "Krix", "Cyd", "Berto", "Patiño", "Yita", "Kathe"]
for n in AMIGOS:
    if n.lower() not in seen:
        seen.add(n.lower()); N.append(n)
def slug(s):
    import unicodedata
    s = unicodedata.normalize("NFD", s.lower()); s = "".join(c for c in s if unicodedata.category(c) != "Mn")
    return "".join(c if c.isalnum() else "_" for c in s)
# Cómo se escribe para la voz (el id no cambia). La tilde obliga a leerlo en español:
# sin ella, "Pipe" sale como la palabra inglesa "paip".
PRON = {
    "Pipe": "Pípe", "Kathe": "Káte", "Cata": "Káta", "Caro": "Cáro", "Mafe": "Máfe", "Majo": "Májo",
    "Pao": "Páo", "Dani": "Dáni", "Nico": "Níco", "Tomi": "Tómi", "Mati": "Máti", "Vale": "Vále",
    "Sofi": "Sófi", "Isa": "Ísa", "Lau": "Láu", "Juli": "Júli", "Mono": "Móno", "Mona": "Móna",
    "Pacho": "Pácho", "Chepe": "Chépe", "Lucho": "Lúcho", "Nacho": "Nácho", "Beto": "Béto",
    "Tavo": "Távo", "Gabo": "Gábo", "Manu": "Mánu", "Moni": "Móni", "Nati": "Náti", "Cami": "Cámi",
    "Andre": "Ándre", "Mari": "Mári", "Tati": "Táti", "Pili": "Píli", "Gaby": "Gábi", "Sami": "Sámi",
    "Coco": "Cóco", "Kike": "Kíke", "Quique": "Kíke", "Rafa": "Ráfa", "Rodri": "Ródri",
    "Fede": "Féde", "Edu": "Édu", "Javi": "Jávi", "Ale": "Ále", "Charly": "Chárli", "Jhony": "Yóni",
    "Leo": "Léo", "Mau": "Máu", "Max": "Mács", "Migue": "Míge", "Nando": "Nándo", "Pancho": "Páncho",
    "Paco": "Páco", "Pepe": "Pépe", "Richi": "Ríchi", "Rocky": "Róqui", "Toti": "Tóti", "Tuto": "Túto",
    "Chucho": "Chúcho", "Memo": "Mémo", "Lalo": "Lálo", "Chalo": "Chálo", "Nena": "Néna",
    "Negra": "Négra", "Negro": "Négro", "Flaca": "Fláca", "Flaco": "Fláco", "Gordo": "Górdo",
    "Gorda": "Górda", "Pelao": "Peláo", "Chino": "Chíno", "China": "Chína", "Mello": "Méllo",
    "Mella": "Mélla", "Kari": "Kári", "Lili": "Líli", "Vivi": "Bíbi", "Yuli": "Yúli", "Yesi": "Yési",
    "Jenny": "Yéni", "Cris": "Crís", "Fabi": "Fábi", "Tefa": "Téfa", "Lore": "Lóre", "Luchi": "Lúchi",
    "Viki": "Bíki", "Ali": "Alí", "Agus": "Águs", "Benja": "Bénja", "Emi": "Émi", "Iani": "Iáni",
    "Sebas": "Sébas", "Santi": "Sánti", "Juancho": "Juáncho", "Juanpa": "Juánpa", "Juanca": "Juánca",
    "Juanes": "Juanés", "Lu": "Lú", "Sol": "Sól", "Fer": "Fér", "Dave": "Déiv", "Toño": "Tóño",
    "Majito": "Majíto", "Mafer": "Mafér", "Johis": "Yójis", "Juanchi": "Juánchi", "Oscarito": "Oscaríto",
    "Robert": "Róber", "Adri": "Ádri", "Caterine": "Caterín", "Kate": "Kéit", "Angie": "Ányi", "Lisette": "Lisét",
    "Dres": "Drés", "Samu": "Sámu", "Juanpis": "Juánpis", "Cyd": "Sid", "Krix": "Kríks", "Cadavid": "Cadavíd", "Berto": "Bérto", "Yita": "Yíta", "Jhon": "Yon", "Jhon Fredy": "Yon Fredy", "Jhonatan": "Yónatan", "Brayan": "Bráyan", "Bryan": "Bráyan", "Kevin": "Kévin",
}
rows = [("frase", i, t, nota) for i, t, nota in F] + [("nombre", "n_" + slug(n), PRON.get(n, n) + ".", "nombre solo, claro") for n in N]
with open("guion.csv", "w", newline="", encoding="utf-8") as fh:
    w = csv.writer(fh); w.writerow(["tipo", "id", "texto", "nota"]); w.writerows(rows)
open("amigos.txt", "w", encoding="utf-8").write("\n".join("n_" + slug(n) for n in AMIGOS) + "\n")
print(len(F), "frases ·", len(N), "nombres ·", sum(len(r[2]) for r in rows), "caracteres")
