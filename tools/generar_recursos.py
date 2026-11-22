"""Genera los recursos del mod a partir de los modelos de Blockbench del usuario.

Lee `bbmodels n textures/` y escribe en `src/main/resources/assets/bettertrainsignals/`:
  - modelos del semaforo (2, 3 y 4 luces) sin las bombillas: las bombillas las pinta el renderer
  - modelos de una bombilla (nucleo y cristal), encendida y apagada (textura del nixie tube de Create)
  - modelo de item del semaforo (con las bombillas apagadas) y modelos del poste (con y sin base)
  - texturas copiadas con nombres del mod y la textura de la ventana (estilo de la estacion de Create)
  - la escena de Ponder (anuncio_parada.nbt)
  - textura de la luz apagada (nixie tube de Create, gris y oscurecido)

Uso: python tools/generar_recursos.py   (necesita Pillow y nbtlib)
"""
import copy
import json
import os
import shutil
import zipfile

import nbtlib
from nbtlib.tag import Byte, Compound, Double, Int, IntArray, List, String
from PIL import Image

RAIZ = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ORIGEN = os.path.join(RAIZ, "bbmodels n textures")
ASSETS = os.path.join(RAIZ, "src", "main", "resources", "assets", "bettertrainsignals")
MOD = "bettertrainsignals"

TEXTURAS = {
    "main_signal_front": f"{MOD}:block/senal_frente",
    "black_color": f"{MOD}:block/senal_negro",
    "light_light_gray_color": f"{MOD}:block/poste_gris_claro",
    "gray_concrete": "minecraft:block/gray_concrete",
    "block/smooth_stone": "minecraft:block/smooth_stone",
}
# zona de cristal de la textura del nixie tube de Create (en coordenadas UV de 0 a 16)
UV_NIXIE = [0.5, 1.5, 5.5, 9.5]
# Todo el conjunto es 1.2 veces mas grande que en Blockbench, centrado en X/Z y apoyado en el suelo.
# Se hace con el "transform" de Forge (loader forge:elements) porque escalado pasaria del limite de 32 px
# de los modelos. El renderer de las bombillas aplica la misma escala (SemaforoRenderer.ESCALA).
ESCALA = 1.2
TRANSFORM_SEMAFORO = {"origin": [0.5, 0, 0.5], "scale": [ESCALA, ESCALA, ESCALA]}
# el poste solo engorda: tiene que seguir midiendo un bloque para poder apilarlo
TRANSFORM_POSTE = {"origin": [0.5, 0, 0.5], "scale": [ESCALA, 1, ESCALA]}
JAR_CREATE = os.path.join(RAIZ, "libs", "create-6.0.8.1.jar")


def leer(nombre):
    with open(os.path.join(ORIGEN, nombre), encoding="utf-8") as f:
        return json.load(f)


def escribir(ruta, datos):
    ruta = os.path.join(ASSETS, ruta)
    os.makedirs(os.path.dirname(ruta), exist_ok=True)
    with open(ruta, "w", encoding="utf-8") as f:
        json.dump(datos, f, indent="\t")
        f.write("\n")


def es_bombilla(e):
    return e.get("name") in ("light_core", "light_glass")


def limpiar(e):
    e = copy.deepcopy(e)
    e.pop("color", None)
    return e


def texturas_de(modelo):
    tex = {}
    for k, v in modelo["textures"].items():
        if k == "particle":
            continue
        tex[k] = TEXTURAS[v]
    return tex


# ---------------------------------------------------------------- semaforo
DISPLAY_SEMAFORO = {
    "gui": {"rotation": [20, 155, 0], "translation": [0, -3.9, 0], "scale": [0.46, 0.46, 0.46]},
    "ground": {"translation": [0, 1, 0], "scale": [0.25, 0.25, 0.25]},
    "fixed": {"rotation": [0, 180, 0], "translation": [0, -3.6, 0], "scale": [0.42, 0.42, 0.42]},
    "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 0, 0], "scale": [0.35, 0.35, 0.35]},
    "thirdperson_lefthand": {"rotation": [75, 45, 0], "translation": [0, 0, 0], "scale": [0.35, 0.35, 0.35]},
    "firstperson_righthand": {"rotation": [0, 135, 0], "translation": [0, -2, 0], "scale": [0.35, 0.35, 0.35]},
    "firstperson_lefthand": {"rotation": [0, 135, 0], "translation": [0, -2, 0], "scale": [0.35, 0.35, 0.35]},
}


def modelos_semaforo():
    for n, fichero in ((2, "standar_signal_2lights.json"), (3, "standar_signal.json"), (4, "standar_signal_4lights.json")):
        m = leer(fichero)
        tex = texturas_de(m)
        tex["particle"] = TEXTURAS["main_signal_front"]
        escribir(f"models/block/semaforo_{n}.json", {
            "credit": "Modelo de Anty48 (Blockbench)",
            "loader": "neoforge:elements",
            "transform": TRANSFORM_SEMAFORO,
            "render_type": "minecraft:cutout",
            "textures": tex,
            "elements": [limpiar(e) for e in m["elements"] if not es_bombilla(e)],
        })

    # una bombilla: la primera (arriba) del modelo de 3 luces; el renderer baja 6 px cada hueco
    m = leer("standar_signal.json")
    primera = []
    for e in m["elements"]:
        if es_bombilla(e):
            primera.append(e)
        elif primera:
            break
    nucleo = [limpiar(e) for e in primera if e["name"] == "light_core"]
    cristal = [limpiar(e) for e in primera if e["name"] == "light_glass"]
    # el nucleo comparte plano con el primer cristal: se adelanta un pelo para que no parpadeen
    for e in nucleo:
        e["from"][2] -= 0.02

    def con_textura(elementos, uv):
        out = []
        for e in elementos:
            e = copy.deepcopy(e)
            for cara in e["faces"].values():
                cara["texture"] = "#luz"
                cara["uv"] = list(uv) if uv else [0, 0, 16, 16]
            out.append(e)
        return out

    for nombre, elems in (("foco_nucleo", nucleo), ("foco_cristal", cristal)):
        escribir(f"models/block/{nombre}.json", {
            "textures": {"luz": f"{MOD}:block/luz_blanca", "particle": f"{MOD}:block/luz_blanca"},
            "elements": con_textura(elems, None),
        })
        escribir(f"models/block/{nombre}_apagado.json", {
            "textures": {"luz": f"{MOD}:block/luz_apagada", "particle": f"{MOD}:block/luz_apagada"},
            "elements": con_textura(elems, UV_NIXIE),
        })

    # item: el modelo de 3 luces entero, con las bombillas apagadas
    tex = texturas_de(m)
    tex["luz"] = f"{MOD}:block/luz_apagada"
    tex["particle"] = TEXTURAS["main_signal_front"]
    elems = []
    for e in m["elements"]:
        e = limpiar(e)
        if es_bombilla(e):
            for cara in e["faces"].values():
                cara["texture"] = "#luz"
                cara["uv"] = list(UV_NIXIE)
        elems.append(e)
    escribir("models/item/semaforo_basico.json", {
        "loader": "neoforge:elements",
        "transform": TRANSFORM_SEMAFORO,
        "render_type": "minecraft:translucent",
        "textures": tex,
        "elements": elems,
        "display": DISPLAY_SEMAFORO,
    })


# ---------------------------------------------------------------- poste
def modelos_poste():
    m = leer("standar_signal_post.json")
    tex = texturas_de(m)
    tex["particle"] = TEXTURAS["gray_concrete"]
    elems = [limpiar(e) for e in m["elements"]]
    escribir("models/block/poste.json", {"parent": "block/block", "loader": "neoforge:elements",
                                          "transform": TRANSFORM_POSTE, "textures": tex, "elements": elems})
    escribir("models/block/poste_sin_base.json", {
        "parent": "block/block", "loader": "neoforge:elements", "transform": TRANSFORM_POSTE, "textures": tex,
        "elements": [e for e in elems if e.get("name") != "base"],
    })
    escribir("models/item/poste_semaforo.json", {"parent": f"{MOD}:block/poste"})


# ---------------------------------------------------------------- texturas
def texturas():
    dest = os.path.join(ASSETS, "textures", "block")
    os.makedirs(dest, exist_ok=True)
    for origen, destino in (("main_signal_front.png", "senal_frente.png"),
                            ("black_color.png", "senal_negro.png"),
                            ("light_light_gray_color.png", "poste_gris_claro.png")):
        shutil.copyfile(os.path.join(ORIGEN, origen), os.path.join(dest, destino))
    Image.new("RGBA", (16, 16), (255, 255, 255, 255)).save(os.path.join(dest, "luz_blanca.png"))

    # luz apagada: el cristal del nixie tube de Create, casi gris y oscurecido
    with zipfile.ZipFile(JAR_CREATE) as jar, jar.open("assets/create/textures/block/nixie_tube.png") as f:
        nixie = Image.open(f).convert("RGBA")
    px = nixie.load()
    for y in range(nixie.height):
        for x in range(nixie.width):
            r, g, b, a = px[x, y]
            gris = 0.3 * r + 0.59 * g + 0.11 * b
            r, g, b = (int((c * 0.15 + gris * 0.85) * 0.45) for c in (r, g, b))
            px[x, y] = (r, g, b, min(255, int(a * 1.5)))
    nixie.save(os.path.join(dest, "luz_apagada.png"))


# ---------------------------------------------------------------- ventana
# Colores sacados de la ventana de la estacion de Create (textures/gui/schedule_2.png)
NEGRO = (0, 0, 0, 255)
LATON_LUZ, LATON, LATON_SOMBRA = (255, 235, 140, 255), (228, 183, 99, 255), (89, 36, 36, 255)
GRIS_LUZ, GRIS, GRIS_SOMBRA = (255, 255, 255, 255), (198, 198, 198, 255), (85, 85, 85, 255)
BORDE_CUERPO = (184, 184, 184, 255)
TRAMA = ((64, 64, 64, 255), (48, 48, 48, 255))
LINEA_FONDO = (120, 120, 120, 255)

ANCHO, ALTO = 240, 200   # deben coincidir con VentanaSemaforo
CABECERA, SEPARADOR, PIE = 15, 5, 30


def ventana():
    im = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    px = im.load()

    def fila_barra(y, luz, medio, sombra, primera=False, ultima=False):
        for x in range(ANCHO):
            if x == 0 or x == ANCHO - 1:
                c = NEGRO
            elif primera:
                c = luz
            elif ultima:
                c = sombra
            elif x <= 2:
                c = luz
            elif x >= ANCHO - 3:
                c = sombra
            else:
                c = medio
            px[x, y] = c

    # cabecera de laton
    for x in range(ANCHO):
        px[x, 0] = NEGRO
        px[x, CABECERA - 1] = NEGRO
    fila_barra(1, LATON_LUZ, LATON, LATON_SOMBRA, primera=True)
    for y in range(2, CABECERA - 2):
        fila_barra(y, LATON_LUZ, LATON, LATON_SOMBRA)
    fila_barra(CABECERA - 2, LATON_LUZ, LATON, LATON_SOMBRA, ultima=True)

    # separador gris claro
    y0 = CABECERA
    fila_barra(y0, GRIS_LUZ, GRIS, GRIS_SOMBRA, primera=True)
    fila_barra(y0 + 1, GRIS_LUZ, GRIS, GRIS_SOMBRA)
    fila_barra(y0 + 2, GRIS_LUZ, GRIS, GRIS_SOMBRA)
    fila_barra(y0 + 3, GRIS_LUZ, GRIS, GRIS_SOMBRA, ultima=True)
    for x in range(ANCHO):
        px[x, y0 + 4] = NEGRO

    # cuerpo oscuro con trama
    cuerpo0, cuerpo1 = CABECERA + SEPARADOR, ALTO - PIE - 1
    for y in range(cuerpo0, cuerpo1):
        for x in range(ANCHO):
            if x <= 1 or x >= ANCHO - 2:
                c = NEGRO
            elif x == 2 or x == ANCHO - 3:
                c = BORDE_CUERPO
            else:
                c = TRAMA[(x + y) % 2]
            px[x, y] = c
    for x in range(ANCHO):
        px[x, cuerpo1] = NEGRO if x <= 1 or x >= ANCHO - 2 else LINEA_FONDO

    # pie gris claro
    p0 = ALTO - PIE
    for x in range(ANCHO):
        px[x, p0] = NEGRO
        px[x, ALTO - 1] = NEGRO
    fila_barra(p0 + 1, GRIS_LUZ, GRIS, GRIS_SOMBRA, primera=True)
    for y in range(p0 + 2, ALTO - 2):
        fila_barra(y, GRIS_LUZ, GRIS, GRIS_SOMBRA)
    fila_barra(ALTO - 2, GRIS_LUZ, GRIS, GRIS_SOMBRA, ultima=True)

    dest = os.path.join(ASSETS, "textures", "gui")
    os.makedirs(dest, exist_ok=True)
    im.save(os.path.join(dest, "semaforo.png"))


# ---------------------------------------------------------------- ponder
def ponder():
    # Se describe con la via a lo largo de X (suelo de x=5 a x=19, tren fuera en x=0..4 avanzando hacia +X,
    # semaforos mirando al oeste) y al guardar se gira todo 90 grados en sentido horario visto desde arriba:
    # la via queda a lo largo de Z, el tren avanza hacia +Z y los semaforos miran al norte, hacia la camara.
    ancho, alto, fondo = 20, 5, 7

    def girar_pos(x, z):
        return fondo - 1 - z, x

    def girar_vec(dx, dz):
        return -dz, dx

    giro = {"north": "east", "east": "south", "south": "west", "west": "north"}

    def girar_props(props):
        if not props:
            return props
        props = dict(props)
        if "facing" in props:
            props["facing"] = giro[props["facing"]]
        if props.get("axis") == "x":
            props["axis"] = "z"
        if props.get("shape") == "xo":
            props["shape"] = "zo"
        return props
    paleta = []
    bloques = []

    def estado(nombre, props=None):
        clave = (nombre, tuple(sorted((props or {}).items())))
        for i, p in enumerate(paleta):
            if p[0] == clave:
                return i
        c = Compound({"Name": String(nombre)})
        if props:
            c["Properties"] = Compound({k: String(v) for k, v in props.items()})
        paleta.append((clave, c))
        return len(paleta) - 1

    def poner(x, y, z, nombre, props=None, nbt=None):
        x, z = girar_pos(x, z)
        props = girar_props(props)
        b = Compound({"pos": List[Int]([Int(x), Int(y), Int(z)]), "state": Int(estado(nombre, props))})
        if nbt is not None:
            b["nbt"] = nbt
        bloques.append(b)

    # suelo de 15x7 como el de Create (nieve y hormigon blanco alternos)
    for x in range(5, 20):
        for z in range(fondo):
            poner(x, 0, z, "minecraft:snow_block" if (x + z) % 2 == 0 else "minecraft:white_concrete")
    # via recta a lo largo de X
    for x in range(5, 20):
        poner(x, 1, 3, "create:track", {"shape": "xo", "turn": "false", "waterlogged": "false"})

    def luz(color, indicacion, enlace=None):
        c = Compound({"Color": Int(color), "Indicacion": String(indicacion)})
        if enlace:
            ex, ez = girar_pos(enlace[0], enlace[2])
            c["Enlace"] = Compound({"X": Int(ex), "Y": Int(enlace[1]), "Z": Int(ez)})
        return c

    def semaforo(x, nombre, ident, enlace):
        poner(x, 1, 5, f"{MOD}:poste_semaforo", {"base": "true"})
        props = {"facing": "west", "luces": "3", "encendida": "true", "powered": "false", "type": "entry_signal"}
        config = Compound({"Luces": List[Compound]([
            luz(0x19E36A, "VIA_LIBRE"), luz(0xFF2A1F, "VIA_OCUPADA"), luz(0xFFC400, "ANUNCIO_PARADA", enlace)])})
        nbt = Compound({
            "id": String(f"{MOD}:semaforo_basico"),
            "TargetDirection": Byte(1), "Ortho": Byte(1), "State": String("GREEN"),
            "TargetTrack": Compound({"X": Int(girar_vec(0, -2)[0]), "Y": Int(-1), "Z": Int(girar_vec(0, -2)[1])}),
            "PrevAxis": List[Double]([Double(girar_vec(1, 0)[0]), Double(0.0), Double(girar_vec(1, 0)[1])]),
            "Id": IntArray([Int(v) for v in ident]),
            "Overlay": String("RENDER"), "Power": Byte(0),
            "Nombre": String(nombre), "Encendidas": Int(1), "Config": config,
        })
        poner(x, 2, 5, f"{MOD}:semaforo_basico", props, nbt)
        poner(x, 3, 5, f"{MOD}:semaforo_cima", {"facing": "west", "encendida": "true"})

    semaforo(10, "Signal 1", (1233196978, 1085163430, -1867091704, 441206372), (16, 2, 5))
    semaforo(16, "Signal 2", (-662004069, 1525891918, -1867091705, 441206373), None)

    # tren pequeno (un vagon de Create con cabina) fuera del suelo, al oeste; mira al este
    td = "create:train_trapdoor"
    abierto = {"half": "top", "open": "true", "powered": "false", "waterlogged": "false"}
    poner(0, 2, 3, td, dict(abierto, facing="west"))
    for x in (1, 2, 3):
        poner(x, 2, 2, td, dict(abierto, facing="north"))
        poner(x, 2, 4, td, dict(abierto, facing="south"))
    poner(1, 2, 3, "create:polished_cut_scorchia_stairs",
          {"facing": "west", "half": "top", "shape": "straight", "waterlogged": "false"})
    poner(2, 2, 3, "create:small_bogey", {"axis": "x", "waterlogged": "false"},
          Compound({"id": String("create:bogey")}))
    poner(3, 2, 3, "create:polished_cut_scorchia_stairs",
          {"facing": "east", "half": "top", "shape": "straight", "waterlogged": "false"})
    poner(4, 2, 3, td, dict(abierto, facing="east"))
    poner(3, 3, 3, "create:controls", {"facing": "east", "open": "false", "waterlogged": "false"})
    poner(2, 3, 3, "create:gray_seat", {"waterlogged": "false"})

    raiz = nbtlib.File({
        "size": List[Int]([Int(fondo), Int(alto), Int(ancho)]),  # girado: X y Z intercambiados
        "entities": List[Compound]([]),
        "blocks": List[Compound](bloques),
        "palette": List[Compound]([p[1] for p in paleta]),
        "DataVersion": Int(3465),
    }, gzipped=True)
    dest = os.path.join(ASSETS, "ponder")
    os.makedirs(dest, exist_ok=True)
    raiz.save(os.path.join(dest, "anuncio_parada.nbt"))


if __name__ == "__main__":
    modelos_semaforo()
    modelos_poste()
    texturas()
    ventana()
    ponder()
    print("Recursos generados en", ASSETS)
