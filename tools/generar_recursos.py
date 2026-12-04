"""Genera los recursos del mod a partir de los modelos de Blockbench del usuario.

Lee `bbmodels n textures/` y escribe en `src/main/resources/assets/bettertrainsignals/`:
  - modelos del semaforo (2, 3 y 4 luces) sin las bombillas: las bombillas las pinta el renderer
  - modelos de una bombilla (nucleo y cristal), encendida y apagada (textura del nixie tube de Create)
  - modelo de item del semaforo (con las bombillas apagadas) y modelos del poste (con y sin base)
  - texturas copiadas con nombres del mod y la textura de la ventana (estilo de la estacion de Create)
  - la escena de Ponder (anuncio_parada.nbt)
  - textura de la luz apagada (nixie tube de Create, gris y oscurecido)
  - modelos de la senal baja (semaforo_bajo): la hace el script con piezas y texturas del semaforo alto
  - estilos (otros modelos parecidos de los dos tipos de senal, sin bloques nuevos) y su blockstate; cada modelo
    tiene ademas una variante "_medio", medio bloque mas abajo, para cuando la senal esta sobre un medio poste
  - postes: normal, medio poste y sus versiones copycat (con la textura copycat_base de Create)
  - modelos de la baliza ASFA que se pinta sobre la via: la pequena (metal) y la normal con un modelo por
    material de las rampas (maderas y casings de Create; lista igual que senal/Baliza.java)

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
    "main_signal_front": f"{MOD}:block/senal_frente_fondo",
    "black_color": f"{MOD}:block/senal_negro",
    "light_light_gray_color": f"{MOD}:block/poste_gris_claro",
    "gray_concrete": "minecraft:block/gray_concrete",
    "gray_concrete_menos_gray": f"{MOD}:block/senal_gris",
    "ASFA_arrow": f"{MOD}:block/baliza_flecha",
    "industrial_iron_block": "create:block/industrial_iron_block",
    "textures used/industrial_iron_block": "create:block/industrial_iron_block",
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
# texturas que los modelos de Blockbench cogen de la carpeta comun "textures used" de Mods Dev
TEXTURAS_COMUNES = os.path.join(os.path.dirname(RAIZ), "textures used")


def leer(nombre):
    with open(os.path.join(ORIGEN, nombre), encoding="utf-8") as f:
        return json.load(f)


def escribir(ruta, datos):
    ruta = os.path.join(ASSETS, ruta)
    os.makedirs(os.path.dirname(ruta), exist_ok=True)
    with open(ruta, "w", encoding="utf-8") as f:
        json.dump(datos, f, indent="\t")
        f.write("\n")


def brazos_mastil(elementos):
    """La pieza en cruz del mastil del modelo del usuario (7.01,0.01,6.01 -> 8.99,h,10.01) va con desfases de
    0.01 px: se metia en la tapa gris del foco de abajo y quedaba a 0.01 px del mastil de encima (Z-fighting bajo
    la cabeza). Se cambia por dos brazos (delante z 6..7 y detras z 9..10) hasta donde llega el mastil estrecho."""
    alto = next((e["to"][1] for e in elementos if e.get("name") == "pole" and e["from"] == [6, 0, 7]), None)
    out = []
    for e in elementos:
        if alto and e.get("from") == [7.01, 0.01, 6.01] and e["to"][0] == 8.99 and e["to"][2] == 10.01:
            tex = next(iter(e["faces"].values()))["texture"]
            out += [caja((7, 0, 6), (9, alto, 7), tex, nombre="pole"), caja((7, 0, 9), (9, alto, 10), tex, nombre="pole")]
        else:
            out.append(e)
    return out


def escribir_con_medio(ruta, modelo):
    """Escribe el modelo y su variante "_medio" (medio bloque mas abajo, para encima de un medio poste).
    Sin oclusion ambiental: puesto en el suelo, Minecraft oscurecia la parte de abajo de la placa (como si tuviera
    sombra) por estar cerca del bloque de debajo. Los modelos de Create de este tipo tambien la quitan."""
    modelo["ambientocclusion"] = False
    if "elements" in modelo:
        modelo["elements"] = brazos_mastil(modelo["elements"])
    escribir(ruta, modelo)
    medio = copy.deepcopy(modelo)
    medio["loader"] = "forge:elements"
    medio["transform"] = dict(medio.get("transform", {}), translation=[0, -0.5, 0])
    medio.pop("parent", None)
    escribir(ruta.replace(".json", "_medio.json"), medio)
    for m, r in ((modelo, ruta), (medio, ruta.replace(".json", "_medio.json"))):
        escribir_diagonal(r, m)


def escribir_diagonal(ruta, modelo):
    """Variante "_diag": el mismo modelo girado 45 grados en sentido horario visto desde arriba (DIAGONAL=true;
    el blockstate le suma los giros de 90 de FACING). En la transformacion de Forge, y negativo = horario."""
    d = copy.deepcopy(modelo)
    d["loader"] = "forge:elements"
    d.pop("parent", None)
    d["transform"] = dict(d.get("transform", {}), rotation={"y": -45})
    d["transform"].setdefault("origin", [0.5, 0, 0.5])
    escribir(ruta.replace(".json", "_diag.json"), d)


def es_bombilla(e):
    return e.get("name") in ("light_core", "light_glass")


def placa_en_dos_capas(elementos, clave_placa):
    """
    La placa del semaforo del usuario (textura con el borde gris pintado) pasa a dos capas iguales: el fondo, gris
    claro con grano y tintindex 0 (se tine con el color del cuerpo, por defecto casi negro), y encima el borde solo
    (sin tinte), como hace el cesped de vanilla con su capa de encima.
    """
    out = []
    for e in elementos:
        caras = e.get("faces", {})
        if not any(c.get("texture") == clave_placa for c in caras.values()):
            out.append(e)
            continue
        fondo = copy.deepcopy(e)
        for c in fondo["faces"].values():
            if c.get("texture") == clave_placa:
                c["tintindex"] = 0
        borde = copy.deepcopy(e)
        borde["faces"] = {k: dict(c, texture="#borde_placa", tintindex=1) for k, c in borde["faces"].items()
                          if c.get("texture") == clave_placa}
        out += [fondo, borde]
    return out


def tintar_cuerpo(elementos):
    """Las caras del cuerpo se tinen con el color 1 (tintindex 0) y las del borde blanco con el color 2 (tintindex 1)."""
    for e in elementos:
        for c in e.get("faces", {}).values():
            if c.get("texture") == "#cuerpo":
                c["tintindex"] = 0
            elif c.get("texture") in ("#borde", "#borde_placa"):
                c["tintindex"] = 1
    return elementos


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


# viseras de los semaforos altos (propiedad VISERA del bloque): 0 cortas, 1 normales (las del usuario), 2 largas
VISERAS = {0: "_cortas", 1: "", 2: "_largas"}


def con_viseras(elementos, visera):
    """Cambia solo las viseras (light_cover) del modelo segun el tipo de visera."""
    viseras = [e for e in elementos if e.get("name") == "light_cover"]
    resto = [e for e in elementos if e.get("name") != "light_cover"]
    if visera == 0:
        viseras = viseras_cortas(viseras, 3)
    elif visera == 2:
        viseras = viseras_largas(viseras, 1.5)
    return resto + viseras


def modelos_semaforo():
    for n, fichero in ((2, "standar_signal_2lights.json"), (3, "standar_signal.json"), (4, "standar_signal_4lights.json")):
        m = leer(fichero)
        tex = texturas_de(m)
        tex["particle"] = TEXTURAS["main_signal_front"]
        tex["borde_placa"] = f"{MOD}:block/senal_frente_borde"
        clave_placa = "#" + next(k for k, v in m["textures"].items() if v == "main_signal_front")
        tex[clave_placa[1:]] = f"{MOD}:block/senal_frente_fondo"
        base = placa_en_dos_capas([limpiar(e) for e in m["elements"] if not es_bombilla(e)], clave_placa)
        for visera, sufijo in VISERAS.items():
            escribir_con_medio(f"models/block/semaforo_{n}{sufijo}.json", {
                "credit": "Modelo de Anty48 (Blockbench)",
                "loader": "forge:elements",
                "transform": TRANSFORM_SEMAFORO,
                "render_type": "minecraft:cutout",
                "textures": tex,
                "elements": con_viseras(base, visera),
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
    # el nucleo, metido dentro del cristal sin compartir ninguna cara con el (si comparten plano, parpadean)
    for e in nucleo:
        e["from"][2], e["to"][2] = 4.3, 4.8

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
    tex["borde_placa"] = f"{MOD}:block/senal_frente_borde"
    elems = []
    for e in m["elements"]:
        e = limpiar(e)
        if es_bombilla(e):
            for cara in e["faces"].values():
                cara["texture"] = "#luz"
                cara["uv"] = list(UV_NIXIE)
        elems.append(e)
    escribir("models/item/semaforo_basico.json", {
        "loader": "forge:elements",
        "transform": TRANSFORM_SEMAFORO,
        "render_type": "minecraft:translucent",
        "textures": tex,
        "elements": placa_en_dos_capas(elems, "#" + next(k for k, v in m["textures"].items() if v == "main_signal_front")),
        "display": DISPLAY_SEMAFORO,
    })


# ---------------------------------------------------------------- senal baja
# Senal baja ADIF (desvios y salidas de vias secundarias): 2 cuerpos negros de 2 focos lado a lado, sobre un soporte
# metalico y un dado de hormigon con la placa del numero delante. Mira al norte como el semaforo alto, sin escalar.
# Los focos son los del semaforo alto (viseras del modelo de Blockbench; nucleo y cristal los pinta el renderer)
# movidos a su sitio. Las medidas tienen que coincidir con SemaforoBajoBlock (FOCOS y la forma).
FOCOS_BAJO = [(4.5, 13), (11.5, 13), (4.5, 7), (11.5, 7)]   # arriba izq, arriba der, abajo izq, abajo der
REF_FOCO = (8, 22.5)                                          # centro de la primera luz del semaforo alto

DISPLAY_BAJO = {
    "gui": {"rotation": [25, 155, 0], "translation": [0, -0.5, 0], "scale": [0.62, 0.62, 0.62]},
    "ground": {"translation": [0, 3, 0], "scale": [0.3, 0.3, 0.3]},
    "fixed": {"rotation": [0, 180, 0], "scale": [0.6, 0.6, 0.6]},
    "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.375, 0.375, 0.375]},
    "thirdperson_lefthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.375, 0.375, 0.375]},
    "firstperson_righthand": {"rotation": [0, 135, 0], "scale": [0.4, 0.4, 0.4]},
    "firstperson_lefthand": {"rotation": [0, 135, 0], "scale": [0.4, 0.4, 0.4]},
}


def caja(desde, hasta, tex, caras=None, nombre=None):
    """Cubo con UV automatica (como Blockbench): cada cara coge el trozo de textura que le corresponde.
    Las coordenadas fuera de 0..16 (la cabeza del semaforo llega a y = 27) se llevan a 0..16 moviendolas de 16 en 16:
    antes se recortaban y esas caras salian con UV de 0 px, con la textura aplastada (parecia Z-fighting)."""
    import math

    def envolver(a, b):
        o = math.floor(min(a, b) / 16) * 16
        return min(max(a - o, 0), 16), min(max(b - o, 0), 16)

    x0, x1 = envolver(desde[0], hasta[0])
    y0, y1 = envolver(desde[1], hasta[1])
    z0, z1 = envolver(desde[2], hasta[2])
    uv = {
        "north": [16 - x1, 16 - y1, 16 - x0, 16 - y0], "south": [x0, 16 - y1, x1, 16 - y0],
        "east": [16 - z1, 16 - y1, 16 - z0, 16 - y0], "west": [z0, 16 - y1, z1, 16 - y0],
        "up": [x0, z0, x1, z1], "down": [x0, 16 - z1, x1, 16 - z0],
    }
    e = {"from": list(desde), "to": list(hasta),
         "faces": {c: {"uv": [round(v, 3) for v in uv[c]], "texture": tex} for c in (caras or uv)}}
    if nombre:
        e["name"] = nombre
    return e


def foco_movido(elementos, dx, dy):
    out = []
    for e in elementos:
        e = limpiar(e)
        e["from"] = [e["from"][0] + dx, e["from"][1] + dy, e["from"][2]]
        e["to"] = [e["to"][0] + dx, e["to"][1] + dy, e["to"][2]]
        if "rotation" in e:
            o = e["rotation"]["origin"]
            e["rotation"]["origin"] = [o[0] + dx, o[1] + dy, o[2]]
        out.append(e)
    return out


def viseras_y_bombilla():
    """Viseras y bombilla (nucleo + cristal) de la primera luz del semaforo alto del usuario."""
    m = leer("standar_signal.json")
    els = m["elements"]
    nucleos = [i for i, e in enumerate(els) if e.get("name") == "light_core"]
    primera = els[nucleos[0]:nucleos[1]]
    viseras = [limpiar(e) for e in primera if e.get("name") == "light_cover"]
    for e in viseras:
        for cara in e["faces"].values():
            cara["texture"] = "#visera"
    return viseras, [e for e in primera if es_bombilla(e)]


def viseras_cortas(viseras, desde_z):
    """Las mismas viseras, pero que no salen mas alla de desde_z (las senales bajas se ven desde arriba)."""
    out = []
    for e in viseras:
        e = copy.deepcopy(e)
        if e["to"][2] <= desde_z:
            continue
        e["from"][2] = max(e["from"][2], desde_z)
        out.append(e)
    return out


def viseras_largas(viseras, cuanto):
    out = []
    for e in viseras:
        e = copy.deepcopy(e)
        if e["from"][2] < 3:
            e["from"][2] -= cuanto
        out.append(e)
    return out


def tapas(xc, yc, z):
    """Tapas grises de detras de un foco (como las del semaforo alto)."""
    return [caja((xc - 1, yc - 2, z), (xc + 1, yc + 2, z + 0.5), "#trasera", nombre="tapa"),
            caja((xc - 2, yc - 1, z + 0.01), (xc + 2, yc + 1, z + 0.51), "#trasera", nombre="tapa")]


def con_borde(desde, hasta, grosor=0.5):
    """Placa negra con un borde blanco alrededor (una placa blanca algo mayor justo detras)."""
    (x0, y0, z0), (x1, y1, z1) = desde, hasta
    return [caja(desde, hasta, "#cuerpo", nombre="placa"),
            caja((x0 - grosor, y0 - grosor, z0 + 0.3), (x1 + grosor, y1 + grosor, z1 + 0.2), "#borde", nombre="borde")]


def marco(x0, y0, x1, y1, z0, z1, g=0.5, tex="#borde"):
    """Marco alrededor de un rectangulo, en el mismo plano y sin solaparse con el (asi no hay Z-fighting)."""
    return [caja((x0 - g, y0 - g, z0), (x0, y1 + g, z1), tex, nombre="marco"),
            caja((x1, y0 - g, z0), (x1 + g, y1 + g, z1), tex, nombre="marco"),
            caja((x0, y1, z0), (x1, y1 + g, z1), tex, nombre="marco"),
            caja((x0, y0 - g, z0), (x1, y0, z1), tex, nombre="marco")]


def disco_con_marco(xc, yc, z0, z1):
    """Disco octogonal negro y su borde blanco alrededor, en el mismo plano y sin solaparse."""
    piezas = disco(xc, yc, z0, z1, "#cuerpo")
    b = "#borde"
    piezas += [caja((xc - 2, yc + 3.5, z0), (xc + 2, yc + 4, z1), b, nombre="marco"),
               caja((xc - 2, yc - 4, z0), (xc + 2, yc - 3.5, z1), b, nombre="marco"),
               caja((xc - 4, yc - 2, z0), (xc - 3.5, yc + 2, z1), b, nombre="marco"),
               caja((xc + 3.5, yc - 2, z0), (xc + 4, yc + 2, z1), b, nombre="marco")]
    for sx in (-1, 1):
        for sy in (-1, 1):
            # escalones de las esquinas: fuera del negro (A llega a 3.5 x 2, B a 3 x 3, C a 2 x 3.5)
            xa, xb = sorted((xc + sx * 3, xc + sx * 3.5))
            ya, yb = sorted((yc + sy * 2, yc + sy * 3))
            piezas.append(caja((xa, ya, z0), (xb, yb, z1), b, nombre="marco"))
            xa, xb = sorted((xc + sx * 2, xc + sx * 3))
            ya, yb = sorted((yc + sy * 3, yc + sy * 3.5))
            piezas.append(caja((xa, ya, z0), (xb, yb, z1), b, nombre="marco"))
    return piezas


def disco(xc, yc, z0, z1, tex, mas=0.0):
    """Disco octogonal de unos 7 px alrededor de un foco, en piezas que NO se solapan (si dos caras iguales
    comparten plano, la oclusion ambiental las hace parpadear)."""
    m = mas
    return [caja((xc - 2 - m, yc - 3.5 - m, z0), (xc + 2 + m, yc + 3.5 + m, z1), tex, nombre="disco"),
            caja((xc - 3 - m, yc - 3 - m, z0), (xc - 2 - m, yc + 3 + m, z1), tex, nombre="disco"),
            caja((xc + 2 + m, yc - 3 - m, z0), (xc + 3 + m, yc + 3 + m, z1), tex, nombre="disco"),
            caja((xc - 3.5 - m, yc - 2 - m, z0), (xc - 3 - m, yc + 2 + m, z1), tex, nombre="disco"),
            caja((xc + 3 + m, yc - 2 - m, z0), (xc + 3.5 + m, yc + 2 + m, z1), tex, nombre="disco")]


# Estilos: el orden y las posiciones de los focos tienen que coincidir con senal/Estilos.java.
ESTILOS_ALTO = [("estandar", 6), ("panel", 6), ("caja", 6), ("discos", 8), ("estrecho", 6), ("alta_velocidad", 6)]
ESTILOS_BAJO = [
    ("estandar", [(4.5, 13), (11.5, 13), (4.5, 7), (11.5, 7)]),
    ("dos", [(8, 12.5), (8, 6.5)]),
    ("posicion", [(4.5, 6.5), (11.5, 6.5), (4.5, 12.5)]),
    ("triangulo", [(8, 12.5), (4.5, 6.5), (11.5, 6.5)]),
    ("caja", [(4.5, 6), (11.5, 6)]),
    ("posicion_der", [(11.5, 6.5), (4.5, 6.5), (11.5, 12.5)]),   # la de posicion, con la luz suelta a la derecha
]
REF_FOCO = (8, 22.5)   # centro de la primera luz del semaforo alto

TEX_ESTILO = {"cuerpo": f"{MOD}:block/senal_cuerpo", "borde": f"{MOD}:block/senal_borde",
              "visera": f"{MOD}:block/senal_negro", "trasera": f"{MOD}:block/senal_gris",
              "poste": "minecraft:block/gray_concrete", "hormigon": "minecraft:block/smooth_stone",
              "particle": f"{MOD}:block/senal_cuerpo"}

DISPLAY_BAJO = {
    "gui": {"rotation": [25, 155, 0], "translation": [0, -0.5, 0], "scale": [0.62, 0.62, 0.62]},
    "ground": {"translation": [0, 3, 0], "scale": [0.3, 0.3, 0.3]},
    "fixed": {"rotation": [0, 180, 0], "scale": [0.6, 0.6, 0.6]},
    "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.375, 0.375, 0.375]},
    "thirdperson_lefthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.375, 0.375, 0.375]},
    "firstperson_righthand": {"rotation": [0, 135, 0], "scale": [0.4, 0.4, 0.4]},
    "firstperson_lefthand": {"rotation": [0, 135, 0], "scale": [0.4, 0.4, 0.4]},
}




def foco_movido(elementos, dx, dy):
    out = []
    for e in elementos:
        e = limpiar(e)
        e["from"] = [e["from"][0] + dx, e["from"][1] + dy, e["from"][2]]
        e["to"] = [e["to"][0] + dx, e["to"][1] + dy, e["to"][2]]
        if "rotation" in e:
            o = e["rotation"]["origin"]
            e["rotation"]["origin"] = [o[0] + dx, o[1] + dy, o[2]]
        out.append(e)
    return out


def aros(focos, z=4.5):
    """Aro negro alrededor de cada cristal (el cristal mide 4x4 px)."""
    piezas = []
    for xc, yc in focos:
        piezas += [caja((xc - 2.5, yc - 2.5, z), (xc - 2, yc + 2.5, 5), "#visera", nombre="aro"),
                   caja((xc + 2, yc - 2.5, z), (xc + 2.5, yc + 2.5, 5), "#visera", nombre="aro"),
                   caja((xc - 2, yc + 2, z), (xc + 2, yc + 2.5, 5), "#visera", nombre="aro"),
                   caja((xc - 2, yc - 2.5, z), (xc + 2, yc - 2, 5), "#visera", nombre="aro")]
    return piezas


def placa_numero(xc, y0, y1, z):
    """Placa del numero de la senal: negra con borde blanco."""
    return con_borde((xc - 2.5, y0, z), (xc + 2.5, y1, z + 0.5), 0.3)


def cuerpo_alto(estilo, focos):
    """Piezas del cuerpo de un estilo del semaforo alto (sin el mastil ni las viseras)."""
    arriba = focos[0][1] + 4.5
    abajo = focos[-1][1] - 4.5
    piezas = []
    if estilo == "panel":       # panel negro con marco blanco (sin solaparse) y tapas grises detras del mastil
        piezas.append(caja((3.5, abajo, 5), (12.5, arriba, 6), "#cuerpo", nombre="placa"))
        piezas += marco(3.5, abajo, 12.5, arriba, 5, 6)
        for xc, yc in focos:
            piezas += tapas(xc, yc, 9)
    elif estilo == "caja":      # caja honda centrada en el mastil, con tapas que sobresalen y caja de cables detras
        piezas += [caja((4.5, abajo, 5), (11.5, arriba, 10), "#cuerpo", nombre="caja"),
                   caja((4, arriba, 4.5), (12, arriba + 0.75, 10.5), "#cuerpo", nombre="tapa_arriba"),
                   caja((4.25, abajo - 0.75, 4.75), (11.75, abajo, 10.25), "#cuerpo", nombre="tapa_abajo"),
                   caja((6, abajo + 2, 10), (10, abajo + 6, 11), "#trasera", nombre="caja_cables")]
    elif estilo == "alta_velocidad":  # cilindro central (centrado en el mastil) y dos hojas altas y estrechas
        # cilindro octogonal en piezas que no se solapan (nucleo y dos escalones a cada lado)
        piezas += [caja((6, abajo, 5), (10, arriba, 10), "#cuerpo", nombre="cilindro"),
                   caja((5.5, abajo, 5.5), (6, arriba, 9.5), "#cuerpo", nombre="cilindro"),
                   caja((10, abajo, 5.5), (10.5, arriba, 9.5), "#cuerpo", nombre="cilindro"),
                   caja((5, abajo, 6), (5.5, arriba, 9), "#cuerpo", nombre="cilindro"),
                   caja((10.5, abajo, 6), (11, arriba, 9), "#cuerpo", nombre="cilindro"),
                   caja((6.5, arriba, 6), (9.5, arriba + 0.75, 9), "#cuerpo", nombre="tapa"),
                   # la de abajo, 0.1 px mas estrecha que el poste por delante y por detras: con 4 focos baja hasta el
                   # poste de debajo y sus caras de delante y detras caian en el mismo plano que las suyas (Z-fighting)
                   caja((6.5, abajo - 0.75, 6.1), (9.5, abajo, 8.9), "#cuerpo", nombre="tapa")]
        y0, y1 = abajo + 1.5, arriba - 1.5
        # cada hoja: placa negra pegada al cilindro y un filo blanco por fuera, arriba y abajo (sin solaparse)
        for x0, x1, fuera in ((2, 5, (1.5, 2)), (11, 14, (14, 14.5))):
            piezas += [caja((x0, y0, 7), (x1, y1, 7.75), "#cuerpo", nombre="hoja"),
                       caja((fuera[0], y0 - 0.5, 7), (fuera[1], y1 + 0.5, 7.75), "#borde", nombre="filo"),
                       caja((x0, y1, 7), (x1, y1 + 0.5, 7.75), "#borde", nombre="filo"),
                       caja((x0, y0 - 0.5, 7), (x1, y0, 7.75), "#borde", nombre="filo")]
    elif estilo == "discos":
        # disco negro delante y, separado 0.15 px por detras (sin tocarlo), uno blanco algo mayor que asoma como
        # borde: ninguna cara blanca comparte plano con una negra. El mastil sigue entero detras, con las tapas.
        for xc, yc in focos:
            piezas += disco(xc, yc, 5, 5.75, "#cuerpo")
            piezas += disco(xc, yc, 5.9, 6.4, "#borde", mas=0.5)
            piezas += tapas(xc, yc, 9)
        # bajando los discos, el mas bajo queda donde el mastil del usuario aun es estrecho: un bloque gris detras
        # lo cubre (tapa el blanco por los lados y por detras), sin tocar el techo del mastil de abajo
        if abajo < 7.99:
            piezas.append(caja((5.02, max(0, abajo), 6.4), (10.98, 7.99, 8.98), "#poste", nombre="relleno"))
        if abajo < 0:
            # por debajo del bloque el disco mas bajo se mete en el poste de abajo: alli el relleno lo envuelve
            # entero (el poste, 1.2 veces mas ancho, llega a z = 10.4 en el mundo: aqui z 10.1 lo tapa)
            piezas.append(caja((5.02, abajo, 6.4), (10.98, 0, 10.1), "#poste", nombre="relleno_poste"))
    elif estilo == "estrecho":  # caja estrecha y poco honda
        # algo mas ancha que el mastil (x 5..11) para que sus lados no coincidan con los del mastil (Z-fighting)
        # caja estrecha centrada en el mastil (lo rodea), sin tapas grises detras
        piezas += [caja((4.75, abajo, 5), (11.25, arriba, 10), "#cuerpo", nombre="caja"),
                   caja((4.5, arriba, 4.75), (11.5, arriba + 0.5, 10.25), "#cuerpo", nombre="tapa_arriba"),
                   caja((4.5, abajo - 0.5, 4.75), (11.5, abajo, 10.25), "#cuerpo", nombre="tapa_abajo")]
    return piezas


# estilos que son una caja alrededor del mastil
CAJAS = ("caja", "estrecho", "alta_velocidad")


def viseras_de(visera, viseras):
    """Viseras de los estilos: acaban en la cara de delante del cuerpo (z = 5), sin meterse dentro."""
    if visera == 0:
        out = viseras_cortas(viseras, 3)
    elif visera == 2:
        out = viseras_largas(viseras, 1.5)
    else:
        out = copy.deepcopy(viseras)
    for e in out:
        e["to"][2] = min(e["to"][2], 5)
    return [e for e in out if e["to"][2] > e["from"][2]]


def cortar_arriba(elementos, alto):
    """Las piezas cortadas a esa altura (lo de encima se quita), con la UV rehecha."""
    out = []
    for i, e in enumerate(elementos):
        if e["from"][1] >= alto:
            continue
        tex = next(iter(e["faces"].values()))["texture"]
        # cada trozo un pelo mas bajo que el anterior: que no compartan el techo
        out.append(caja(tuple(e["from"]), (e["to"][0], min(e["to"][1], alto - 0.01 * len(out)), e["to"][2]), tex,
                        caras=list(e["faces"]), nombre=e.get("name")))
    return out


def cuerpo_bajo(estilo, focos):
    piezas = []
    if estilo == "estandar":    # 2 cuerpos de 2 focos sobre un soporte y un dado de hormigon con la placa
        piezas += [caja((1.5, 0, 3.5), (14.5, 3, 12.5), "#hormigon", nombre="dado"),
                   caja((4.5, 0.5, 3), (11.5, 2.75, 3.5), "#visera", nombre="placa_numero"),
                   caja((1, 3, 4.5), (15, 4, 9.5), "#trasera", nombre="soporte")]
        for xc in (4.5, 11.5):
            piezas += [caja((xc - 2.5, 4, 5), (xc + 2.5, 16, 9), "#cuerpo", nombre="cuerpo"),
                       caja((xc - 3, 4.5, 5), (xc - 2.5, 15.5, 9), "#cuerpo", nombre="cuerpo"),
                       caja((xc + 2.5, 4.5, 5), (xc + 3, 15.5, 9), "#cuerpo", nombre="cuerpo")]
        fondo = 9
    elif estilo == "dos":       # panel pequeno con borde sobre un pie corto con brida
        piezas += [caja((5, 0, 4), (11, 1.5, 10), "#hormigon", nombre="base"),
                   caja((6, 1.5, 5.5), (10, 2, 8.5), "#trasera", nombre="brida"),
                   caja((7, 2, 6), (9, 3, 8), "#trasera", nombre="pie")]
        piezas += con_borde((4.5, 3, 5), (11.5, 16, 7.5))
        fondo = 7.5
    elif estilo in ("posicion", "posicion_der"):  # cabeza en abanico sobre una base con caja de cables
        piezas += [caja((3, 0, 4), (13, 2, 10), "#hormigon", nombre="base"),
                   caja((5, 2, 8.5), (11, 4, 10.5), "#trasera", nombre="caja_cables"),
                   caja((1.5, 2, 5), (14.5, 9.5, 8.5), "#cuerpo", nombre="cabeza"),
                   caja((1.5, 9.5, 5), (8, 15.5, 8.5), "#cuerpo", nombre="cabeza"),
                   caja((8, 9.5, 5), (11, 12.5, 8.5), "#cuerpo", nombre="cabeza"),
                   caja((8, 12.5, 5), (9.5, 14, 8.5), "#cuerpo", nombre="cabeza")]
        fondo = 8.5
    elif estilo == "triangulo":  # triangulo sobre un pie
        piezas += [caja((4, 0, 4), (12, 0.5, 10), "#hormigon", nombre="base"),
                   caja((6.5, 0.5, 5.5), (9.5, 2.5, 8.5), "#trasera", nombre="pie"),
                   caja((1.5, 2.5, 5), (14.5, 9.5, 8), "#cuerpo", nombre="cabeza"),
                   caja((4.5, 9.5, 5), (11.5, 15.5, 8), "#cuerpo", nombre="cabeza"),
                   caja((3, 9.5, 5), (4.5, 11, 8), "#cuerpo", nombre="cabeza"),
                   caja((11.5, 9.5, 5), (13, 11, 8), "#cuerpo", nombre="cabeza")]
        fondo = 8
    else:                       # caja baja a ras de suelo, con tapa, patas y bisagras
        piezas += [caja((1, 0, 4.5), (15, 0.5, 10.5), "#hormigon", nombre="base"),
                   caja((1.5, 1, 5), (14.5, 10, 10), "#cuerpo", nombre="caja"),
                   caja((1, 10, 4.5), (15, 11, 10.5), "#cuerpo", nombre="tapa"),
                   caja((2, 0.5, 5.5), (4, 1, 9.5), "#trasera", nombre="pata"),
                   caja((12, 0.5, 5.5), (14, 1, 9.5), "#trasera", nombre="pata"),
                   caja((3, 10.25, 10.5), (5, 10.75, 11), "#trasera", nombre="bisagra"),
                   caja((11, 10.25, 10.5), (13, 10.75, 11), "#trasera", nombre="bisagra")]
        fondo = 10
    if estilo == "posicion_der":  # el mismo abanico, al reves (luz suelta a la derecha); los focos ya vienen al reves
        piezas = [espejo(e) for e in piezas]
    for xc, yc in focos:
        piezas += tapas(xc, yc, fondo)
    return piezas  # sin aros: las viseras cortas ya hacen de aro (y se solapaban con ellas)


def espejo(e):
    """La pieza reflejada de izquierda a derecha (x -> 16 - x)."""
    e = copy.deepcopy(e)
    x0, x1 = e["from"][0], e["to"][0]
    e["from"][0], e["to"][0] = 16 - x1, 16 - x0
    caras = e["faces"]
    if "east" in caras and "west" in caras:
        caras["east"], caras["west"] = caras["west"], caras["east"]
    return e


def blockstate(nombre, variantes):
    ruta = os.path.join(ASSETS, "blockstates", f"{nombre}.json")
    with open(ruta, "w", encoding="utf-8") as f:
        json.dump({"variants": variantes}, f, indent=2)
        f.write("\n")


GIROS = {"north": 0, "east": 90, "south": 180, "west": 270}


def variante(modelo, giro):
    v = {"model": f"{MOD}:block/{modelo}"}
    if giro:
        v["y"] = giro
    return v


def modelos_estilos():
    viseras, bombilla = viseras_y_bombilla()

    # ---- alto: el estandar es el modelo del usuario (modelos_semaforo); los demas se hacen aqui
    for estilo, paso in ESTILOS_ALTO[1:]:
        for n in (2, 3, 4):
            m = leer({2: "standar_signal_2lights.json", 3: "standar_signal.json", 4: "standar_signal_4lights.json"}[n])
            mastil = [limpiar(e) for e in m["elements"] if e.get("name") == "pole"]
            for e in mastil:
                for cara in e["faces"].values():
                    cara["texture"] = "#poste"
            focos = [(8, REF_FOCO[1] - paso * i) for i in range(n)]
            if estilo in CAJAS:  # la caja rodea el mastil: solo queda el trozo de debajo (sin caras que coincidan)
                mastil = cortar_arriba(mastil, focos[-1][1] - 4.5 - 0.75)
            cuerpo = mastil + cuerpo_alto(estilo, focos)
            for visera, sufijo in VISERAS.items():
                elems = copy.deepcopy(cuerpo)
                for xc, yc in focos:
                    elems += foco_movido(viseras_de(visera, viseras), xc - REF_FOCO[0], yc - REF_FOCO[1])
                escribir_con_medio(f"models/block/semaforo_{estilo}_{n}{sufijo}.json", {
                    "credit": "Modelo generado por tools/generar_recursos.py con piezas del semaforo de Anty48",
                    "loader": "forge:elements", "transform": TRANSFORM_SEMAFORO, "render_type": "minecraft:cutout",
                    "textures": TEX_ESTILO, "elements": tintar_cuerpo(elems)})
    variantes = {}
    for d, g in GIROS.items():
        for n in (2, 3, 4):
            for e, (estilo, _) in enumerate(ESTILOS_ALTO):
                base = f"semaforo_{n}" if e == 0 else f"semaforo_{estilo}_{n}"
                for visera, sufijo in VISERAS.items():
                    for medio in ("false", "true"):
                        for diag in ("false", "true"):
                            variantes[f"facing={d},luces={n},estilo={e},visera={visera},medio={medio},diagonal={diag}"] = \
                                variante(base + sufijo + ("_medio" if medio == "true" else "")
                                         + ("_diag" if diag == "true" else ""), g)
    blockstate("semaforo_basico", variantes)
    blockstate("semaforo_basico_copycat", variantes)  # mismos modelos; el mastil lo cambia ModeloCopia
    # item del copycat: el del semaforo con el mastil de copycat (gris liso, sin material)
    item = json.load(open(os.path.join(ASSETS, "models", "item", "semaforo_basico.json"), encoding="utf-8"))
    for k, v in item["textures"].items():   # mastil y tapas grises de detras, de zinc de copycat
        if v in ("minecraft:block/gray_concrete", f"{MOD}:block/senal_gris"):
            item["textures"][k] = f"{MOD}:block/copycat_liso"
    escribir("models/item/semaforo_basico_copycat.json", item)

    # ---- bajo: viseras cortas (se tiene que ver desde arriba)
    cortas = viseras_cortas(viseras, 3.5)
    for e in cortas:  # que acaben en la cara de delante del cuerpo (z = 5), sin meterse dentro
        e["to"][2] = min(e["to"][2], 5)
    cortas = [e for e in cortas if e["to"][2] > e["from"][2]]
    for e, (estilo, focos) in enumerate(ESTILOS_BAJO):
        elems = cuerpo_bajo(estilo, focos)
        for xc, yc in focos:
            elems += foco_movido(cortas, xc - REF_FOCO[0], yc - REF_FOCO[1])
        tintar_cuerpo(elems)
        nombre = "semaforo_bajo" if e == 0 else f"semaforo_bajo_{estilo}"
        modelo = {"credit": "Modelo generado por tools/generar_recursos.py con piezas del semaforo de Anty48",
                  "parent": "block/block", "render_type": "minecraft:cutout", "textures": TEX_ESTILO, "elements": elems}
        escribir_con_medio(f"models/block/{nombre}.json", modelo)
        if e == 0:  # item: el estandar con las bombillas apagadas
            luces = []
            for xc, yc in focos:
                for el in foco_movido(bombilla, xc - REF_FOCO[0], yc - REF_FOCO[1]):
                    for cara in el["faces"].values():
                        cara["texture"] = "#luz"
                        cara["uv"] = list(UV_NIXIE)
                    luces.append(el)
            escribir("models/item/semaforo_bajo.json", {
                "parent": "block/block", "render_type": "minecraft:translucent",
                "textures": dict(TEX_ESTILO, luz=f"{MOD}:block/luz_apagada"), "elements": elems + luces,
                "display": DISPLAY_BAJO})
    variantes = {}
    for d, g in GIROS.items():
        for e, (estilo, _) in enumerate(ESTILOS_BAJO):
            base = "semaforo_bajo" if e == 0 else f"semaforo_bajo_{estilo}"
            for medio in ("false", "true"):
                for diag in ("false", "true"):
                    variantes[f"facing={d},estilo={e},medio={medio},diagonal={diag}"] = variante(
                        base + ("_medio" if medio == "true" else "") + ("_diag" if diag == "true" else ""), g)
    blockstate("semaforo_bajo", variantes)


# ---------------------------------------------------------------- cuarta luz aparte
# Semaforo alto de 4 luces con la cuarta "aparte": la cabeza es la de 3 y la cuarta va debajo, en una placa
# octogonal de 10 px (lo que mide de ancho la cabeza estandar en el centro) con su borde, adelantada respecto al
# poste; detras, una cajita redonda como las de la cabeza y de ella un brazo hasta el poste. No es parte del
# bloque: la pinta SemaforoRenderer (tintada con los colores del semaforo) en el sitio de la luz, como las
# bombillas. Se hace en las coordenadas de la primera luz (REF_FOCO); el renderer la baja y la adelanta
# (SemaforoBlock.posicionCuartaAparte). Dos juegos de texturas: el del estandar (las de su placa) y el de los estilos.

# medias alturas del octogono por franjas de x (desde el centro): fuera el borde, dentro el cuerpo (0.5 px menos)
OCTOGONO_FUERA = [(0, 2.5, 5), (2.5, 3.5, 4.5), (3.5, 4.5, 3.5), (4.5, 5, 2.5)]
OCTOGONO_DENTRO = [(0, 2, 4.5), (2, 3, 4), (3, 4, 3), (4, 4.5, 2)]


def octogono(xc, yc, z0, z1):
    """Placa octogonal: cuerpo y borde en piezas que no se solapan (mismo plano, sin Z-fighting)."""
    def alto(franjas, x):
        return next((h for a, b, h in franjas if a <= x < b), 0)

    def piezas_franja(a, b, y0, y1, tex):
        if a == 0:   # la franja del centro va entera, de -b a b
            return [caja((xc - b, yc + y0, z0), (xc + b, yc + y1, z1), tex, nombre="placa_cuarta")]
        return [caja((xc - b, yc + y0, z0), (xc - a, yc + y1, z1), tex, nombre="placa_cuarta"),
                caja((xc + a, yc + y0, z0), (xc + b, yc + y1, z1), tex, nombre="placa_cuarta")]

    piezas = []
    for a, b, h in OCTOGONO_DENTRO:
        piezas += piezas_franja(a, b, -h, h, "#cuerpo")
    cortes = sorted({v for a, b, _ in OCTOGONO_FUERA + OCTOGONO_DENTRO for v in (a, b)})
    for a, b in zip(cortes, cortes[1:]):
        fuera, dentro = alto(OCTOGONO_FUERA, a), alto(OCTOGONO_DENTRO, a)
        if dentro == 0:
            piezas += piezas_franja(a, b, -fuera, fuera, "#borde")
        else:
            piezas += piezas_franja(a, b, dentro, fuera, "#borde") + piezas_franja(a, b, -fuera, -dentro, "#borde")
    return piezas


def modelos_cuarta_luz():
    viseras, _ = viseras_y_bombilla()
    xc, yc = REF_FOCO
    # texturas del estandar: el fondo de su placa (gris claro con grano, se tine con el color 1) y su borde gris
    fondo = Image.open(os.path.join(ASSETS, "textures", "block", "senal_frente_fondo.png")).convert("RGBA")
    trozo = fondo.crop((0, 2, 8, 18))
    tex = Image.new("RGBA", (16, 16))
    tex.paste(trozo, (0, 0))
    tex.paste(trozo, (8, 0))
    tex.save(os.path.join(ASSETS, "textures", "block", "cuarta_fondo.png"))
    borde = Image.open(os.path.join(ASSETS, "textures", "block", "senal_frente_borde.png")).convert("RGBA")
    gris = next(c for c in borde.getdata() if c[3] > 0)
    Image.new("RGBA", (16, 16), gris).save(os.path.join(ASSETS, "textures", "block", "cuarta_borde.png"))
    juegos = {"": TEX_ESTILO,
              "_estandar": dict(TEX_ESTILO, cuerpo=f"{MOD}:block/cuarta_fondo", borde=f"{MOD}:block/cuarta_borde",
                                particle=f"{MOD}:block/cuarta_fondo")}
    for juego, texturas_ in juegos.items():
        for visera, sufijo in VISERAS.items():
            elems = octogono(xc, yc, 5, 6)
            # cajita redonda detras (como las tapas de la cabeza) y el brazo hasta el poste: mas estrecho que el
            # mastil (sin caras en el mismo plano que las suyas) y metido 0.75 px dentro de el
            elems += [caja((xc - 1, yc - 2, 6), (xc + 1, yc + 2, 7.5), "#trasera", nombre="caja"),
                      caja((xc - 2, yc - 1, 6), (xc - 1, yc + 1, 7.5), "#trasera", nombre="caja"),
                      caja((xc + 1, yc - 1, 6), (xc + 2, yc + 1, 7.5), "#trasera", nombre="caja"),
                      caja((xc - 0.75, yc - 0.75, 7.5), (xc + 0.75, yc + 0.75, 6.75 + ADELANTO_CUARTA), "#cuerpo",
                           nombre="brazo")]
            elems += viseras_de(visera, viseras)
            escribir(f"models/block/cuarta_luz{juego}{sufijo}.json", {
                "credit": "Modelo generado por tools/generar_recursos.py con piezas del semaforo de Anty48",
                "textures": texturas_, "elements": tintar_cuerpo(elems)})


ADELANTO_CUARTA = 4   # px que se adelanta la placa (tiene que coincidir con SemaforoBlock.ADELANTO_CUARTA)


# ---------------------------------------------------------------- poste
def modelos_poste():
    m = leer("standar_signal_post.json")
    tex = texturas_de(m)
    tex["particle"] = TEXTURAS["gray_concrete"]
    elems = [limpiar(e) for e in m["elements"]]
    escribir("models/block/poste.json", {"parent": "block/block", "loader": "forge:elements",
                                          "transform": TRANSFORM_POSTE, "textures": tex, "elements": elems})
    escribir("models/block/poste_sin_base.json", {
        "parent": "block/block", "loader": "forge:elements", "transform": TRANSFORM_POSTE, "textures": tex,
        "elements": [e for e in elems if e.get("name") != "base"],
    })
    escribir("models/item/poste_semaforo.json", {"parent": f"{MOD}:block/poste"})

    def recortado(elementos, alto):
        """Las piezas del poste cortadas a esa altura (medio poste), con la UV rehecha."""
        out = []
        for e in elementos:
            if e["from"][1] >= alto:
                continue
            # cada trozo un pelo mas bajo que el anterior: si comparten techo, parpadean
            e2 = caja(tuple(e["from"]), (e["to"][0], min(e["to"][1], alto - 0.01 * len(out)), e["to"][2]),
                      next(iter(e["faces"].values()))["texture"], caras=list(e["faces"]), nombre=e.get("name"))
            out.append(e2)
        return out

    def copycat(modelo):
        """Copycat sin material: cada cara con un trozo de copycat_poste hecho a su medida (marco entero)."""
        modelo = copy.deepcopy(modelo)
        modelo["textures"] = {k: f"{MOD}:block/copycat_poste" for k in modelo["textures"]}
        modelo["textures"]["particle"] = "create:block/copycat_base"
        for e in modelo["elements"]:
            for nombre, cara in e["faces"].items():
                w, h = tam_cara(e, nombre)
                x0, y0 = zona_copycat(w, h)
                cara["uv"] = [x0, y0, x0 + w / 2, y0 + h / 2]
                cara.pop("rotation", None)
        return modelo

    medio = recortado(elems, 8)
    modelos = {
        "poste": {"elements": elems},
        "poste_sin_base": {"elements": [e for e in elems if e.get("name") != "base"]},
        "medio_poste": {"elements": medio},
        "medio_poste_sin_base": {"elements": [e for e in medio if e.get("name") != "base"]},
    }
    for nombre, m in modelos.items():
        completo = {"parent": "block/block", "loader": "forge:elements", "transform": TRANSFORM_POSTE,
                    "render_type": "minecraft:cutout", "textures": tex, "elements": m["elements"]}
        if nombre.startswith("medio"):
            escribir(f"models/block/{nombre}.json", completo)
        escribir(f"models/block/{nombre}_copycat.json", copycat(completo))
    def sin_base(modelo):
        return modelo.replace("_copycat", "") + "_sin_base" + ("_copycat" if "copycat" in modelo else "")

    # variantes "_diag" (giradas 45 grados) de todos los postes
    for nombre in ("poste", "poste_sin_base", "medio_poste", "medio_poste_sin_base"):
        for suf in ("", "_copycat"):
            ruta = f"models/block/{nombre}{suf}.json"
            with open(os.path.join(ASSETS, ruta), encoding="utf-8") as f:
                escribir_diagonal(ruta, json.load(f))

    def md(modelo, diag):
        return {"model": f"{MOD}:block/{modelo}{'_diag' if diag == 'true' else ''}"}

    for bloque, modelo in (("poste_semaforo", "poste"), ("medio_poste_semaforo", "medio_poste"),
                           ("poste_semaforo_copycat", "poste_copycat"),
                           ("medio_poste_semaforo_copycat", "medio_poste_copycat")):
        variantes = {}
        for diag in ("false", "true"):
            if bloque.startswith("medio"):
                # doble (dos medios en el mismo bloque) = un poste entero; en el copycat cada mitad lleva su material
                entero = modelo.replace("medio_", "")
                variantes[f"base=true,doble=false,diagonal={diag}"] = md(modelo, diag)
                variantes[f"base=false,doble=false,diagonal={diag}"] = md(sin_base(modelo), diag)
                variantes[f"base=true,doble=true,diagonal={diag}"] = md(entero, diag)
                variantes[f"base=false,doble=true,diagonal={diag}"] = md(sin_base(entero), diag)
            else:
                variantes[f"base=true,diagonal={diag}"] = md(modelo, diag)
                variantes[f"base=false,diagonal={diag}"] = md(sin_base(modelo), diag)
        blockstate(bloque, variantes)
        if bloque == "poste_semaforo":
            continue
        escribir(f"models/item/{bloque}.json", {"parent": f"{MOD}:block/{modelo}"})

    # poste con placa: el poste y una placa negra delante (cara norte); el texto lo pinta PlacaRenderer.
    # En el copycat solo el poste copia el material: la placa usa su propia textura y ModeloCopia no la toca.
    # poste con placa: el bloque es solo el poste; la placa negra la pinta PlacaRenderer (con su texto) a la altura
    # que escoja el jugador (PlacaBlockEntity.altura, de pixel en pixel, puede salirse un poco del bloque). El item
    # lleva la placa en su sitio de siempre. En el copycat solo el poste copia el material.
    placa = caja((4, 8, 4.5), (12, 15, 6), "#placa", nombre="placa")
    escribir("models/block/placa_poste.json", {
        "textures": {"placa": "minecraft:block/black_concrete", "particle": "minecraft:block/black_concrete"},
        "elements": [copy.deepcopy(placa)]})
    for sufijo, base in (("", modelos["poste"]), ("_sin_base", modelos["poste_sin_base"])):
        normal = {"parent": "block/block", "loader": "forge:elements", "transform": TRANSFORM_POSTE,
                  "render_type": "minecraft:cutout", "textures": dict(tex),
                  "elements": base["elements"]}
        escribir(f"models/block/poste_placa{sufijo}.json", normal)
        escribir_diagonal(f"models/block/poste_placa{sufijo}.json", normal)
        cc = copycat(dict(normal, elements=base["elements"]))
        escribir(f"models/block/poste_placa{sufijo}_copycat.json", cc)
        escribir_diagonal(f"models/block/poste_placa{sufijo}_copycat.json", cc)
        if sufijo == "":   # items: con la placa
            escribir("models/item/poste_placa_semaforo.json", dict(normal, textures=dict(tex, placa="minecraft:block/black_concrete"),
                                                                  elements=base["elements"] + [copy.deepcopy(placa)]))
            cci = copy.deepcopy(cc)
            cci["textures"]["placa"] = "minecraft:block/black_concrete"
            cci["elements"].append(copy.deepcopy(placa))
            escribir("models/item/poste_placa_semaforo_copycat.json", cci)
    giro = {"north": 0, "east": 90, "south": 180, "west": 270}
    for bloque, sufijo in (("poste_placa_semaforo", ""), ("poste_placa_semaforo_copycat", "_copycat")):
        variantes = {}
        for f, y in giro.items():
            for b in ("true", "false"):
                for diag in ("false", "true"):
                    m = f"{MOD}:block/poste_placa{'' if b == 'true' else '_sin_base'}{sufijo}{'_diag' if diag == 'true' else ''}"
                    variantes[f"base={b},facing={f},diagonal={diag}"] = dict({"model": m}, **({"y": y} if y else {}))
        blockstate(bloque, variantes)


# ---------------------------------------------------------------- texturas
def texturas():
    dest = os.path.join(ASSETS, "textures", "block")
    os.makedirs(dest, exist_ok=True)
    for origen, destino in (("light_light_gray_color.png", "poste_gris_claro.png"),
                            (os.path.join(TEXTURAS_COMUNES, "gray_concrete_menos_gray.png"), "senal_gris.png")):
        shutil.copyfile(os.path.join(ORIGEN, origen), os.path.join(dest, destino))
    Image.new("RGBA", (16, 16), (255, 255, 255, 255)).save(os.path.join(dest, "luz_blanca.png"))
    import random
    azar = random.Random(11)

    def grano(minimo, maximo):
        v = azar.randint(minimo, maximo)
        return (v, v, min(255, v + 4), 255)

    # cuerpo de los estilos: gris claro con grano; se tine (por defecto casi negro) -> negro con algo de textura
    cuerpo = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            cuerpo.putpixel((x, y), grano(165, 235))
    cuerpo.save(os.path.join(dest, "senal_cuerpo.png"))
    # placa del semaforo del usuario en dos capas: fondo (todo lo opaco, con grano, para tenir) y borde (encima)
    frente = Image.open(os.path.join(ORIGEN, "main_signal_front.png")).convert("RGBA")
    fondo = Image.new("RGBA", frente.size, (0, 0, 0, 0))
    borde = Image.new("RGBA", frente.size, (0, 0, 0, 0))
    for y in range(frente.height):
        for x in range(frente.width):
            r, g, b, a = frente.getpixel((x, y))
            if a == 0:
                continue
            fondo.putpixel((x, y), grano(165, 235))
            if r > 100:  # el borde gris claro del usuario
                borde.putpixel((x, y), (r, g, b, a))
    fondo.save(os.path.join(dest, "senal_frente_fondo.png"))
    borde.save(os.path.join(dest, "senal_frente_borde.png"))
    # negro de las viseras: algo mas oscuro y con mas grano que el del usuario
    negro = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            v = azar.randint(15, 33)
            negro.putpixel((x, y), (v, v + 1, v + 4, 255))
    negro.save(os.path.join(dest, "senal_negro.png"))
    # borde blanco de los paneles y discos, con un poco de ruido como las texturas del usuario
    import random
    azar = random.Random(7)
    borde = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            v = azar.choice((214, 218, 222, 226))
            borde.putpixel((x, y), (v, v, v + 2, 255))
    borde.save(os.path.join(dest, "senal_borde.png"))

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


# ---------------------------------------------------------------- baliza ASFA
# Mismo orden y nombres que senal/Baliza.java (MATERIALES): el renderer pide block/baliza/normal_<nombre>.
MADERAS = ["oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry", "bamboo", "crimson", "warped"]
CASINGS = ["andesite_casing", "brass_casing"]
# metales de la baliza pequena (mismo orden que Baliza.METALES)
METALES = [("create", "industrial_iron_block"), ("create", "weathered_iron_block"), ("minecraft", "iron_block"),
           ("minecraft", "copper_block"), ("minecraft", "oxidized_copper"), ("create", "zinc_block"),
           ("create", "brass_block")]

# Los casings tienen un borde de 2 px: en lugar de recortar un trozo de la textura (el borde saldria solo en
# algunos lados), cada cara usa una zona de una textura propia hecha a su medida con el borde en los cuatro lados.
# Caras de las rampas: 6x16 (arriba/abajo), 16x3 (lados, con la zona de 3x16 girada) y 6x3 (puntas).
ZONAS_CASING = {(6, 16): (0, 0), (3, 16): (6, 0), (6, 3): (9, 0)}


def textura_casing(nombre):
    with zipfile.ZipFile(JAR_CREATE) as jar, jar.open(f"assets/create/textures/block/{nombre}.png") as f:
        casing = Image.open(f).convert("RGBA")
    out = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for (w, h), (x0, y0) in ZONAS_CASING.items():
        for y in range(h):
            for x in range(w):
                # los 2 px de cada lado salen del borde de la textura; el centro, del centro
                sx = x if x < w - 2 else x + (16 - w)
                sy = y if y < h - 2 else y + (16 - h)
                out.putpixel((x0 + x, y0 + y), casing.getpixel((sx, sy)))
    out.save(os.path.join(ASSETS, "textures", "block", f"baliza_{nombre}.png"))


# Zonas de copycat_poste.png (32x32, 2 px de textura por unidad de UV): una por tamano de cara de los postes,
# cada una con el marco de copycat_base entero (esquinas y bordes) y el centro recortado del centro.
ZONAS_COPYCAT = {}


def zona_copycat(w, h):
    w, h = max(1, round(w)), max(1, round(h))
    if (w, h) not in ZONAS_COPYCAT:
        ZONAS_COPYCAT[(w, h)] = None
    return ZONAS_COPYCAT_POS.get((w, h), (0, 0))


ZONAS_COPYCAT_POS = {}


def textura_copycat_poste():
    """Coloca las zonas pedidas en una textura de 32x32 y pinta cada una con el marco de copycat_base."""
    with zipfile.ZipFile(JAR_CREATE) as jar, jar.open("assets/create/textures/block/copycat_base.png") as f:
        base = Image.open(f).convert("RGBA")
    out = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    x, y, alto_fila = 0, 0, 0
    for (w, h) in sorted(ZONAS_COPYCAT, key=lambda t: -t[1]):
        if x + w > 32:
            x, y, alto_fila = 0, y + alto_fila, 0
        ZONAS_COPYCAT_POS[(w, h)] = (x / 2, y / 2)
        for j in range(h):
            for i in range(w):
                # 2 px de marco en cada lado; el centro sale del centro de copycat_base
                sx = i if i < 2 else 15 - (w - 1 - i) if i >= w - 2 else min(13, 2 + (i - 2) * 12 // max(1, w - 4))
                sy = j if j < 2 else 15 - (h - 1 - j) if j >= h - 2 else min(13, 2 + (j - 2) * 12 // max(1, h - 4))
                out.putpixel((x + i, y + j), base.getpixel((sx, sy)))
        x += w
        alto_fila = max(alto_fila, h)
    out.save(os.path.join(ASSETS, "textures", "block", "copycat_poste.png"))
    # zinc liso de copycat (sin marco ni huecos) para el mastil y las tapas del semaforo copycat sin material:
    # los mismos tonos claros que el marco de copycat_base
    import random
    azar = random.Random(5)
    tonos = [base.getpixel((x, y)) for y in range(16) for x in range(16)
             if base.getpixel((x, y))[3] > 0 and sum(base.getpixel((x, y))[:3]) > 300]
    liso = Image.new("RGBA", (16, 16))
    for j in range(16):
        for i in range(16):
            liso.putpixel((i, j), azar.choice(tonos))
    liso.save(os.path.join(ASSETS, "textures", "block", "copycat_liso.png"))


def tam_cara(e, cara):
    dx, dy, dz = (round(abs(e["to"][i] - e["from"][i])) for i in range(3))
    return {"up": (dx, dz), "down": (dx, dz), "north": (dx, dy), "south": (dx, dy), "east": (dz, dy), "west": (dz, dy)}[cara]


def caras_casing(e):
    e = copy.deepcopy(e)
    for nombre, cara in e["faces"].items():
        w, h = tam_cara(e, nombre)
        girada = (w, h) not in ZONAS_CASING
        if girada:
            w, h = h, w
        x0, y0 = ZONAS_CASING[(w, h)]
        cara["uv"] = [x0, y0, x0 + w, y0 + h]
        cara.pop("rotation", None)
        if girada:
            cara["rotation"] = 90
    return e


# La cara de arriba de la baliza mide 6x8 px. La flecha se dibuja al doble de resolucion (12x16 en una textura de
# 32x32, uv [0, 0, 6, 8]) imitando la placa de Create (create:block/track_signal_indicator): marco claro de 1 px,
# fondo oscuro con algo de ruido y un chevron claro apuntando hacia arriba (= -Z, igual que el de Create).
MARCO_CREATE = [(106, 106, 106), (115, 114, 114), (127, 122, 122)]
FONDO_CREATE = [(77, 77, 81), (82, 82, 86), (92, 91, 94), (70, 70, 73), (73, 73, 77), (74, 74, 79), (77, 75, 79),
                (81, 81, 82), (79, 79, 82)]
CHEVRON_CREATE = [(115, 114, 114), (127, 122, 122)]
CHEVRON = {6: (5, 6), 7: (4, 5, 6, 7), 8: (3, 4, 7, 8), 9: (3, 8)}


def textura_flecha():
    import random
    azar = random.Random(48)
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    for y in range(16):
        for x in range(12):
            if x < 2 or x > 9 or y < 2 or y > 13:
                c = azar.choice(MARCO_CREATE)
            elif x in CHEVRON.get(y, ()):
                c = azar.choice(CHEVRON_CREATE)
            else:
                c = azar.choice(FONDO_CREATE)
            im.putpixel((x, y), c + (255,))
    im.save(os.path.join(ASSETS, "textures", "block", "baliza_flecha.png"))


def con_flecha(m, elementos):
    """La cara con la flecha usa la zona de 6x8 de la textura nueva (1 px de Blockbench = 2 de la textura)."""
    clave = "#" + next(k for k, v in m["textures"].items() if v == "ASFA_arrow")
    for e in elementos:
        for cara in e["faces"].values():
            if cara.get("texture") == clave:
                cara["uv"] = [0, 0, 6, 8]
                cara.pop("rotation", None)
    return elementos


def modelos_baliza():
    for c in CASINGS:
        textura_casing(c)
    textura_flecha()

    m = leer("track_signal_link_small.json")
    tex = texturas_de(m)
    tex["particle"] = tex["0"]
    clave_metal = next(k for k, v in m["textures"].items() if v.endswith("industrial_iron_block"))
    elems = con_flecha(m, [limpiar(e) for e in m["elements"]])
    for ns, metal in METALES:   # mismo orden que Baliza.METALES
        escribir(f"models/block/baliza/pequena_{metal}.json", {
            "credit": "Modelo de Anty48 (Blockbench)", "textures": dict(tex, **{clave_metal: f"{ns}:block/{metal}"}),
            "elements": elems})

    m = leer("track_signal_link.json")
    # la textura de las rampas (grupo "maderas") es la que en Blockbench apunta a los tablones de roble
    clave = next(k for k, v in m["textures"].items() if v.endswith("oak_planks"))
    grupo = next(g for g in m["groups"] if isinstance(g, dict) and g["name"] == "maderas")
    rampas = set(grupo["children"])
    base = {k: TEXTURAS[v] for k, v in m["textures"].items() if k not in ("particle", clave)}
    for madera in MADERAS:
        tex = dict(base, **{clave: f"minecraft:block/{madera}_planks", "particle": base["0"]})
        escribir(f"models/block/baliza/normal_{madera}_planks.json", {
            "credit": "Modelo de Anty48 (Blockbench)", "textures": tex,
            "elements": con_flecha(m, [limpiar(e) for e in m["elements"]])})
    for casing in CASINGS:
        tex = dict(base, **{clave: f"{MOD}:block/baliza_{casing}", "particle": base["0"]})
        escribir(f"models/block/baliza/normal_{casing}.json", {
            "credit": "Modelo de Anty48 (Blockbench)", "textures": tex,
            "elements": con_flecha(m, [caras_casing(limpiar(e)) if i in rampas else limpiar(e)
                                       for i, e in enumerate(m["elements"])])})


# ---------------------------------------------------------------- ventana
# Colores sacados de la ventana de la estacion de Create (textures/gui/schedule_2.png)
NEGRO = (0, 0, 0, 255)
LATON_LUZ, LATON, LATON_SOMBRA = (255, 235, 140, 255), (228, 183, 99, 255), (89, 36, 36, 255)
GRIS_LUZ, GRIS, GRIS_SOMBRA = (255, 255, 255, 255), (198, 198, 198, 255), (85, 85, 85, 255)
BORDE_CUERPO = (184, 184, 184, 255)
TRAMA = ((64, 64, 64, 255), (48, 48, 48, 255))
LINEA_FONDO = (120, 120, 120, 255)

ANCHO, ALTO = 320, 220   # deben coincidir con VentanaSemaforo (textura de 512 x 256)
CABECERA, SEPARADOR, PIE = 15, 5, 30


def ventana():
    im = Image.new("RGBA", (512, 256), (0, 0, 0, 0))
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
    verde, rojo, amarillo = 0x19E36A, 0xFF2A1F, 0xFFC400
    # dos semaforos: el 1 anuncia la parada del 2 (escenas de anuncio de parada, parpadeo, retardo, desvio, redstone)
    ponder_estructura("anuncio_parada", [
        (10, "Signal 1", (1233196978, 1085163430, -1867091704, 441206372),
         [(verde, "VIA_LIBRE", None), (rojo, "VIA_OCUPADA", None), (amarillo, "ANUNCIO_PARADA", (16, 2, 5))]),
        (16, "Signal 2", (-662004069, 1525891918, -1867091705, 441206373),
         [(verde, "VIA_LIBRE", None), (rojo, "VIA_OCUPADA", None), (amarillo, "ANUNCIO_PARADA", None)]),
    ])
    # tres semaforos: el 1 anuncia precaucion (el 2 esta en anuncio de parada porque el 3 esta en rojo)
    ponder_estructura("tres_semaforos", [
        (8, "Signal 1", (1233196978, 1085163430, -1867091704, 441206380),
         [(verde, "VIA_LIBRE", None), (rojo, "VIA_OCUPADA", None), (0x3A7BFF, "ANUNCIO_PRECAUCION", (12, 2, 5))]),
        (12, "Signal 2", (1233196978, 1085163430, -1867091704, 441206381),
         [(verde, "VIA_LIBRE", None), (rojo, "VIA_OCUPADA", None), (amarillo, "ANUNCIO_PARADA", (16, 2, 5))]),
        (16, "Signal 3", (1233196978, 1085163430, -1867091704, 441206382),
         [(verde, "VIA_LIBRE", None), (rojo, "VIA_OCUPADA", None), (amarillo, "ANUNCIO_PARADA", None)]),
    ])
    ponder_desvio()


def ponder_desvio():
    """
    Desvio de verdad para la escena de "ocupada, desvio libre": via principal a lo largo de Z (x = 3) y, desde
    z = 9, una curva en S hasta una via paralela en x = 6 (z = 16 a 19). Antes del desvio, el semaforo 1 (senal de
    cruce). La curva se guarda como la guarda Create (TrackBlockEntity "Connections"; coordenadas ya giradas).
    """
    def v(x, y, z):
        return Compound({"V": List[Double]([Double(x), Double(y), Double(z)])})

    def bp(x, y, z):
        return Compound({"X": Int(x), "Y": Int(y), "Z": Int(z)})

    def conexion(otra, inicio, inicio_otra, eje, eje_otra, primaria):
        return Compound({
            "Girder": Byte(0), "Primary": Byte(1 if primaria else 0),
            "Positions": List[Compound]([bp(0, 0, 0), bp(*otra)]),
            "Starts": List[Compound]([v(*inicio), v(*inicio_otra)]),
            "Axes": List[Compound]([v(*eje), v(*eje_otra)]),
            "Normals": List[Compound]([v(0, 1, 0), v(0, 1, 0)]),
            "Material": String("create:andesite"),
        })

    a, b = (3, 1, 9), (6, 1, 16)   # extremos de la curva (en coordenadas finales)
    dx, dz = b[0] - a[0], b[2] - a[2]
    curva_a = Compound({"id": String("create:track"), "Connections": List[Compound]([
        conexion((dx, 0, dz), (0.5, 0, 1.0), (dx + 0.5, 0, dz), (0, 0, 1), (0, 0, -1), True)])})
    curva_b = Compound({"id": String("create:track"), "Connections": List[Compound]([
        conexion((-dx, 0, -dz), (0.5, 0, 0.0), (-dx + 0.5, 0, -dz + 1.0), (0, 0, -1), (0, 0, 1), False)])})
    recta = {"shape": "zo", "turn": "false", "waterlogged": "false"}
    giro = {"shape": "zo", "turn": "true", "waterlogged": "false"}
    extra = [(a[0], a[1], a[2], "create:track", giro, curva_a), (b[0], b[1], b[2], "create:track", giro, curva_b)]
    extra += [(6, 1, z, "create:track", recta, None) for z in (17, 18, 19)]
    verde, rojo, amarillo = 0x19E36A, 0xFF2A1F, 0xFFC400
    ponder_estructura("desvio", [
        (7, "Signal 1", (1233196978, 1085163430, -1867091704, 441206390),
         [(verde, "VIA_LIBRE", None), (rojo, "VIA_OCUPADA", None), (amarillo, "OCUPADA_DESVIO_LIBRE", None)]),
    ], extra=extra, sin_via=[9], cruce=True)


def ponder_estructura(archivo, semaforos, extra=(), sin_via=(), cruce=False):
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
    # via recta a lo largo de X (menos donde va otra cosa, como el arranque de una curva)
    for x in range(5, 20):
        if x not in sin_via:
            poner(x, 1, 3, "create:track", {"shape": "xo", "turn": "false", "waterlogged": "false"})
    # bloques ya en coordenadas finales (sin girar): las curvas guardan vectores que no se giran aqui
    for x, y, z, nombre, props, nbt in extra:
        b = Compound({"pos": List[Int]([Int(x), Int(y), Int(z)]), "state": Int(estado(nombre, props))})
        if nbt is not None:
            b["nbt"] = nbt
        bloques.append(b)

    def luz(color, indicacion, enlace=None):
        c = Compound({"Color": Int(color), "Indicacion": String(indicacion)})
        if enlace:
            ex, ez = girar_pos(enlace[0], enlace[2])
            c["Enlace"] = Compound({"X": Int(ex), "Y": Int(enlace[1]), "Z": Int(ez)})
        return c

    def semaforo(x, nombre, ident, luces):
        poner(x, 1, 5, f"{MOD}:poste_semaforo", {"base": "true"})
        props = {"facing": "west", "luces": "3", "encendida": "true", "powered": "false",
                 "type": "cross_signal" if cruce else "entry_signal"}
        config = Compound({"Luces": List[Compound]([luz(c, i, e) for c, i, e in luces])})
        nbt = Compound({
            "id": String(f"{MOD}:semaforo_basico"),
            # sentido de la placa de la via: hacia donde van los trenes que ve el semaforo (con 1 salia al reves)
            "TargetDirection": Byte(0), "Ortho": Byte(1), "State": String("GREEN"),
            "TargetTrack": Compound({"X": Int(girar_vec(0, -2)[0]), "Y": Int(-1), "Z": Int(girar_vec(0, -2)[1])}),
            "PrevAxis": List[Double]([Double(girar_vec(1, 0)[0]), Double(0.0), Double(girar_vec(1, 0)[1])]),
            "Id": IntArray([Int(v) for v in ident]),
            "Overlay": String("RENDER"), "Power": Byte(0),
            "Nombre": String(nombre), "Encendidas": Int(1), "Config": config,
        })
        poner(x, 2, 5, f"{MOD}:semaforo_basico", props, nbt)
        poner(x, 3, 5, f"{MOD}:semaforo_cima", {"facing": "west", "encendida": "true"})

    for x, nombre, ident, luces in semaforos:
        semaforo(x, nombre, ident, luces)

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
    raiz.save(os.path.join(dest, f"{archivo}.nbt"))


if __name__ == "__main__":
    modelos_semaforo()
    modelos_poste()          # pide las zonas de copycat_poste (primera pasada, para saber los tamanos)
    textura_copycat_poste()  # coloca las zonas y pinta la textura
    modelos_poste()          # segunda pasada, ya con las zonas colocadas
    modelos_estilos()
    modelos_cuarta_luz()
    texturas()
    modelos_baliza()
    ventana()
    ponder()
    print("Recursos generados en", ASSETS)
