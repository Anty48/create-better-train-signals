# Create: Better Train Signals

Addon de Create 6 (Forge 1.20.1) con semáforos ferroviarios personalizables. El semáforo hace el mismo trabajo
que la señal de Create (se enlaza a la vía igual) y añade luces configurables y el anuncio de parada.

Hay un port a **NeoForge 1.21.1** en la rama `neoforge-1.21.1` de este mismo repo (carpeta aparte,
`../Create-Better-Train-Signals-NeoForge-1.21.1`).

## Contenido

- **Semáforo básico español** (`semaforo_basico`). Se coloca como la señal de Create: clic en la vía y luego donde va.
  - Clic derecho: ventana al estilo de la estación de Create.
    - Nombre (por defecto `Signal #n`).
    - De 2 a 4 luces.
    - Para cada luz: color (paleta de 5 básicos + colores propios, máximo 25) e indicación: vía libre, vía ocupada,
      anuncio de parada o siempre apagada.
    - Cada luz de anuncio de parada anuncia un semáforo concreto (buscador por nombre) o el siguiente más cercano.
    - Botón **Guardar como predeterminado**: los semáforos que coloque el jugador empiezan con esas luces.
  - Ponder del anuncio de parada: se abre con el **?** de la ventana (mantener W).
- **Poste de semáforo** (`poste_semaforo`): solo el de abajo lleva base.
- Recetas:
  - Semáforo: señal de Create, nixie tube y tinte negro, en columna.
  - Poste: hormigón blanco sobre hormigón gris, salen 4.

## Estructura

```
src/main/java/bettertrainsignals/
  BetterTrainSignals, ModBlocks   mod principal y registros
  block/     SemaforoBlock (hereda SignalBlock de Create), SemaforoBlockEntity, SemaforoCimaBlock (parte de arriba,
             invisible, recoge los clics), PosteBlock
  senal/     ConfigSemaforo (luces), Indicacion, LecturaVia (grafo de vías de Create), RegistroSemaforos (nombres)
  red/       paquetes: abrir la ventana, guardar semáforo, guardar predeterminado
  client/    VentanaSemaforo, Paleta, SemaforoRenderer (bombillas), TiposRender
  ponder/    escena del anuncio de parada
bbmodels n textures/   modelos de Blockbench del usuario (fuente de los modelos del mod)
tools/generar_recursos.py   genera modelos, texturas, la textura de la ventana y la escena de Ponder
libs/                  jars de Create (no se suben; ver libs/README.md)
```

Si cambian los modelos de Blockbench: `python tools/generar_recursos.py` (necesita Pillow y nbtlib).

## Compilar y probar

```
./gradlew build        # jar en build/libs/
./gradlew runClient    # cliente de pruebas con Create y JEI
```

Requiere los jars de `libs/` (ver `libs/README.md`).

## Catálogo de señales

Informe con la checklist de tipos de señal: https://claude.ai/code/artifact/66af807a-f5f0-4a08-ba9c-d89ca162249a
(copia local en [`docs/catalogo-senales.md`](docs/catalogo-senales.md)).
