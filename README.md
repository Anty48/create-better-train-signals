# Create: Better Train Signals

Addon de Create 6 (Forge 1.20.1) con semáforos ferroviarios europeos personalizables.
La cabeza hace el mismo trabajo que la señal de Create (se enlaza a la vía igual) y añade:

- **Ámbar:** sección libre pero la señal que la cierra está en rojo.
- **Personalización** de la cabeza (estilo por país, orden y color de los focos, ámbar sí/no) y de los soportes (tipo y color).

## Estado

| Parte | Estado |
|---|---|
| Proyecto Gradle + dependencias de Create | Hecho, compila |
| Cabeza de semáforo (hereda la señal de Create) | Hecho, modelo provisional |
| Cálculo del ámbar | Hecho, sin probar en partida |
| Focos encendidos (renderer) | Hecho, posiciones provisionales |
| Soporte (tipo y color en blockstate) | Hecho, modelo provisional |
| Modelos por país | Pendiente (bbmodels en `modelos/`) |
| Ventana de personalización de cabeza y soporte | Pendiente |
| Recetas | Pendiente |

## Estructura

```
src/main/java/bettertrainsignals/
  BetterTrainSignals.java      mod principal
  ModBlocks.java               registros (bloques, items, block entity, pestaña creativa)
  block/
    CabezaSemaforoBlock        extiende SignalBlock de Create + orientación
    CabezaSemaforoBlockEntity  extiende SignalBlockEntity; calcula el aspecto con ámbar
    SoporteBlock               decorativo: TIPO y COLOR en el blockstate
  senal/
    Aspecto                    APAGADO, ROJO, AMBAR, VERDE
    ColorFoco                  color con el que se pinta un foco (solo estético)
    ConfigCabeza               estilo + lista de focos (posición, color, aspecto) + ámbar sí/no
    LecturaVia                 lee el grafo de vías de Create para saber si la siguiente señal está en rojo
  client/
    CabezaSemaforoRenderer     pinta los focos encendidos y la marca sobre la vía
modelos/                       bbmodels y json de Blockbench (ver modelos/README.md)
libs/                          jars de Create (no se suben; ver libs/README.md)
```

## Compilar y probar

```
./gradlew build        # jar en build/libs/
./gradlew runClient    # cliente de pruebas con Create y JEI
```

Requiere los jars de `libs/` (ver `libs/README.md`). Se compila con Java 17 (Gradle lo descarga si hace falta).

## Catálogo de señales

El informe con la checklist de tipos de señal, fotos y prioridades está en Claude Docs:
https://claude.ai/code/artifact/66af807a-f5f0-4a08-ba9c-d89ca162249a

Copia local (sin la checklist editable): [`docs/catalogo-senales.md`](docs/catalogo-senales.md), con las fotos en `docs/fotos/`.
