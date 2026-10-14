# modelos/

Aquí van los `.bbmodel` y los `.json` exportados de Blockbench antes de meterlos en el mod.
Yo los paso a `src/main/resources/assets/bettertrainsignals/` y saco de ellos la posición de los focos.

## Nombres de archivo

`<id>_<variante>.bbmodel` usando el ID de la checklist del informe:

| Ejemplo | Qué es |
|---|---|
| `a1_adif_alta_3.bbmodel` | España alta, 3 focos |
| `a1_adif_alta_4.bbmodel` | España alta, 4 focos |
| `b1_adif_baja.bbmodel` | España baja 2x2 |
| `soporte_mastil_redondo.bbmodel` | Soporte (uno por tipo; el color va por textura) |

## Reglas para que encajen sin retoques

1. **Tipo de proyecto:** *Java Block/Item*. 1 bloque = 16 px. Si la cabeza ocupa más de 1 bloque, dímelo.
2. **Orientación:** la cara con los focos mira al **norte** (-Z en Blockbench). El mod gira el modelo según hacia dónde se coloque.
3. **Focos:** modela cada lente **apagada** (cristal oscuro). La luz la pinta el mod encima, a brillo máximo.
   Llama a cada lente `foco_0`, `foco_1`, ... de arriba abajo (o de izquierda a derecha en la misma fila).
   Si una lente cambia de color (Italia), es un solo `foco_N`.
4. **Visera / capuchón:** sí, como piezas normales del modelo.
5. **Texturas:** PNG de 16x16 o múltiplos. Para los soportes, una textura por color con el mismo mapeado UV
   (`soporte_gris.png`, `soporte_negro.png`, ...).
6. **Placas** (número, Mastschild, Nf): piezas separadas, con nombre `placa_*`, para poder ocultarlas desde la interfaz.
