# Señales luminosas europeas — catálogo para el mod

Copia local del 14 oct 2026. El original, con la checklist editable, está en Claude Docs:
https://claude.ai/code/artifact/66af807a-f5f0-4a08-ba9c-d89ca162249a

## Alcance y criterios

El catálogo cubre solo señales luminosas (semáforos) de vía convencional con 2 a 4 focos y tres estados funcionales: rojo (sección ocupada), ámbar (sección libre pero la siguiente señal está en rojo) y verde (vía libre).

- **Entra:** señales altas principales de bloqueo y señales bajas/enanas de maniobra o salida de vías secundarias.
- **Fuera por ahora:** señales mecánicas (brazos, discos), señales de alta velocidad con muchos focos y combinaciones, indicadores de velocidad numéricos y pantallas de dirección.
- **Agrupación:** si dos países usan una pantalla casi igual, se modela una sola variante y se indica qué países representa.
- **Prioridad:** P1 = primer lote (muy reconocible y simple), P2 = segundo lote, P3 = opcional.
- **Colores del mod:** cada foco se asigna a uno de los tres estados; el blanco, el violeta o el verde intermitente de algunos países son solo cosméticos (un foco puede «hacer de verde» aunque se pinte blanco).

## Checklist maestra

13 tipos de señal: 7 altas y 6 bajas. El primer lote (P1) son 6 modelos: España alta y baja, Francia, Alemania, Reino Unido y una genérica.

| ID | Señal | Países que representa | Focos | Colores (arriba → abajo) | Prioridad | Estado |
| --- | --- | --- | --- | --- | --- | --- |
| A1 | ADIF, señal alta convencional | España | 3 (o 4) | verde, rojo, amarillo; con 4: verde, rojo, blanco, amarillo | P1 | Pendiente |
| A2 | SNCF, *cible* A | Francia | 3 de 5 huecos + œilleton | verde, rojo, amarillo (huecos libres para 2.º rojo y blanco) | P1 | Pendiente |
| A3 | DB, Ks de varios tramos | Alemania | 3 en triángulo | rojo arriba; verde abajo-izquierda, amarillo abajo-derecha | P1 | Pendiente |
| A4 | Network Rail, *colour light* | Reino Unido, Irlanda, Irlanda del Norte | 3 o 4 | 4 aspectos: amarillo, verde, amarillo, rojo; 3 aspectos: verde, amarillo, rojo | P1 | Pendiente |
| A5 | ProRail, *lichtsein* | Países Bajos | 3 | amarillo y verde arriba en orden variable; rojo siempre abajo | P2 | Pendiente |
| A6 | RFI, disco redondo (*vela*) o caja de estación | Italia | 1 por disco, 1–3 discos | una lente que cambia: rojo, amarillo o verde | P2 | Pendiente |
| A7 | Genérica de 3 focos | Comodín para países sin modelo propio | 3 | configurable | P1 | Pendiente |
| B1 | ADIF, señal baja | España | 4 (2 cuerpos de 2) | rojo, verde (a veces blanco), amarillo, blanco | P1 | Pendiente |
| B2 | SNCF, *carré violet* | Francia | 2 | violeta (parada), blanco (maniobra) | P2 | Pendiente |
| B3 | DB, enana Sh / Ls | Alemania | 4 | 2 rojos en horizontal (parada), 2 blancos en diagonal (maniobra) | P2 | Pendiente |
| B4 | Network Rail, *ground position light* | Reino Unido, Irlanda | 3 en triángulo | rojo + blanco en horizontal (parada), 2 blancos en diagonal (vía libre) | P2 | Pendiente |
| B5 | ProRail, *dwergsein* | Países Bajos | 3 en triángulo | rojo + 2 focos (colores por confirmar) | P3 | Pendiente |
| B6 | RFI, *segnale basso* | Italia | 2–3 | por confirmar | P3 | Pendiente |

A4 agrupa Reino Unido e Irlanda porque usan el mismo sistema. En las bajas, el violeta francés y los blancos actúan como rojo y verde del mod.

## Fichas: señales altas

Cada ficha indica qué tiene que llevar el modelo y qué se configura en la interfaz de la cabeza.

### A1 — España, ADIF señal alta (P1)

Pantalla negra ovalada con borde blanco y focos en vertical. ADIF fija el orden de arriba abajo: **verde, rojo, blanco, azul, amarillo**; una señal de bloqueo normal solo lleva verde, rojo y amarillo. Debajo suele ir un foco redondo suelto y la placa negra con el número («4N-II», «S2»).

- **Configurable:** 3 o 4 focos, con o sin blanco, con o sin ámbar, con o sin foco auxiliar.
- **Montaje:** mástil con escalera o colgada de marquesina.

![Señal alta ADIF 4N-II con pantalla de 3 focos y foco auxiliar](fotos/es_alta_4N-II.jpg)

![Señal S2 en Santander, rojo en el foco central](fotos/es_alta_feve_S2.jpg)

![Señal de 4 focos con rojo encendido](fotos/es_alta_4focos.jpg)

![Señal S1-2 colgada de la marquesina en Madrid-Chamartín](fotos/es_colgada_chamartin.jpg)

### A2 — Francia, SNCF *cible* A (P1)

Panel negro con borde blanco y 5 huecos en vertical; la versión de bloqueo usa verde arriba, rojo y amarillo abajo. El *carré* (parada absoluta) enciende 2 rojos. Debajo lleva la placa «Nf» y, en el *sémaphore*, un pequeño foco blanco (œilleton).

- **Configurable:** qué huecos llevan lente, 1 o 2 rojos, œilleton sí/no, forma alta o en L (cible H).

![Cible SNCF con amarillo encendido abajo](fotos/fr_cible_avertissement.jpg)

![Cible SNCF mostrando carré: dos rojos](fotos/fr_cible_carre.jpg)

### A3 — Alemania, DB Ks de varios tramos (P1)

Pantalla negra alta y rectangular: rojo arriba en el centro, verde abajo a la izquierda, amarillo abajo a la derecha. Un único foco encendido por aspecto. En el mástil, el *Mastschild* blanco-rojo-blanco con triángulo amarillo.

- **Configurable:** Ks principal (solo rojo y verde) o Ks de varios tramos (con amarillo); marcador de mástil.

![Ks de varios tramos en mástil con Mastschild](fotos/de_ks_mehrabschnitt.jpg)

![Esquema de la pantalla Ks con todos los focos encendidos](fotos/de_ks_schirm.jpg)

![Señales Ks montadas en muro de túnel, Leipzig](fotos/de_zwerg_leipzig.jpg)

### A4 — Reino Unido e Irlanda, *colour light* (P1)

Cabeza negra con viseras sobre cada foco. En 4 aspectos, de arriba abajo: amarillo, verde, amarillo, rojo; el doble amarillo es el preaviso. En 3 aspectos: verde, amarillo, rojo. Placa blanca con el número de señal.

- **Configurable:** 3 o 4 aspectos; doble amarillo queda para una fase posterior.

![Cabezas LED de 4 aspectos mostrando rojo, amarillo, doble amarillo y verde](fotos/uk_aspectos_led.jpg)

![Señal B39 en Bristol con indicador de ruta](fotos/uk_senal_aws.jpg)

### A5 — Países Bajos, ProRail *lichtsein* (P2)

Pantalla negra estrecha con remate redondeado y 3 focos en vertical. Según la normativa holandesa, el rojo va siempre abajo y el amarillo y el verde pueden ir arriba en cualquier orden, según la antigüedad. Es el caso perfecto para el selector de orden de colores.

![Señales ProRail en pórtico](fotos/nl_portico.jpg)

### A6 — Italia, RFI disco redondo (P2)

Disco negro redondo (*vela*) con borde blanco y una sola lente que cambia de color. Las señales con más aspectos apilan 2 o 3 discos. En estaciones modernas los discos se sustituyen por cajas cuadradas con borde blanco.

- **Configurable:** número de discos, disco o caja cuadrada.

![Dos discos RFI apilados, rojo encendido](fotos/it_vela.jpg)

![Cajas cuadradas de salida en Bologna Centrale](fotos/it_partenza_cuadrada.jpg)

### A7 — Genérica (P1)

Caja negra sencilla de 3 focos sin rasgos de país, para quien no quiera elegir estilo. Es el modelo provisional que ya lleva el mod.

## Fichas: señales bajas y de maniobra

Las bajas van a ras de suelo o en poste corto y protegen salidas de vías secundarias y desvíos. En el mod funcionan igual que las altas.

### B1 — España, ADIF señal baja (P1)

Es la que describes: 2 cuerpos negros de 2 focos cada uno, lado a lado, sobre un dado de hormigón con la placa del número («S2-2»). Rojo arriba a la izquierda; el foco de paso puede ser verde o blanco según la señal.

- **Configurable:** color de cada uno de los 4 focos (verde ↔ blanco), base de hormigón o poste corto.

![Señal baja ADIF S2-2 con rojo encendido](fotos/es_baja_S2-2.jpg)

![Señal baja S1-3 delante de una señal alta](fotos/es_baja_S1-3.jpg)

### B2 — Francia, *carré violet* (P2)

Parada para maniobras: violeta = parada, blanco = maniobra autorizada. Se monta en una *cible* baja a ras de suelo o, en playas de vías, en una *cible* alta como la de la foto.

![Cible SNCF con carré violeta encendido](fotos/fr_carre_violet.jpg)

### B3 — Alemania, enana Sh / Ls (P2)

Caja baja con 2 rojos en horizontal (Sh 0, parada) y 2 blancos en diagonal (Sh 1, maniobra). Placa blanca con número y franja roja.

![Enana alemana con dos rojos encendidos](fotos/de_zwerg_sh.jpg)

### B4 — Reino Unido e Irlanda, *ground position light* (P2)

Cabeza pequeña con forma de abanico y 3 focos: rojo + blanco en horizontal es parada; 2 blancos en diagonal es vía libre. Las antiguas (antes de 1996) llevaban 2 rojos.

![Aspectos de la ground position light británica](fotos/uk_gpl.jpg)

### B5 — Países Bajos, *dwergsein* (P3)

Cuerpo negro con 3 focos en triángulo sobre un pie corto, con placa amarilla de número en negro. Solo se usa en playas de vías a 40 km/h como máximo.

![Dwergsein 366 en Amsterdam Centraal, rojo encendido](fotos/nl_dwergsein.jpg)

### B6 — Italia, *segnale basso* (P3)

Caja negra pequeña a ras de suelo con placa de número. Colores por confirmar antes de modelar.

![Señal baja italiana con placa 36](fotos/it_basso.jpg)

## Señales complejas aparcadas

Estas señales se dejan fuera del primer lote porque su significado depende de combinaciones de varios focos o de luces intermitentes.

| Señal | Países | Por qué se aparca |
| --- | --- | --- |
| ADIF alta velocidad (LAV) | España | Hasta 5 focos (verde, rojo, blanco, azul, amarillo), intermitentes y pantallas de velocidad |
| H/V luminosas y ÖBB | Alemania (red antigua), Austria | Combinan verde + amarillo a la vez y llevan señal previa aparte |
| Typ L / Typ N | Suiza | «Imágenes de marcha» numeradas con varias luces a la vez |
| Infrabel | Bélgica | Doble amarillo en diagonal, verde-amarillo en horizontal, cifras y chevrons blancos |
| PKP PLK, SŽCZ | Polonia, Chequia, Eslovaquia | Hasta 5 focos con combinaciones, intermitentes y franjas de velocidad |
| Señales de 5 focos tipo OSShD | Rusia, Bálticos, Ucrania | Amarillo, verde, rojo, amarillo, blanco con combinaciones |
| Trafikverket, Bane NOR | Suecia, Noruega | El aspecto depende de cuántos verdes se encienden |

El mod ya permite varios focos para un mismo aspecto (así se hace el *carré* francés de 2 rojos), así que estas señales se podrán añadir más adelante sin cambiar la base.

## Mástiles y soportes

Con 6 tipos de soporte y 4 acabados se cubren todas las señales del catálogo; las placas van aparte como accesorio.

| Soporte | Dónde se ve | Señales que lo usan | Prioridad |
| --- | --- | --- | --- |
| Mástil tubular redondo | Lo más común en Europa | Altas de casi todos los países | P1 |
| Mástil de perfil / celosía con escalera | Señales altas de línea, Alemania y España | Altas | P1 |
| Colgado (de marquesina, pórtico o techo) | Estaciones cubiertas, túneles (Chamartín) | Altas | P1 |
| Ménsula de pared | Túneles, muros, andenes estrechos | Altas | P2 |
| Base baja de hormigón | Señales bajas españolas, enanas alemanas | Bajas | P1 |
| Poste corto (0,5–1 m) | Señales bajas en andén | Bajas | P2 |

**Acabados de color:** gris galvanizado (por defecto), negro, gris claro (Francia) y blanco.

**Accesorios (placas) para la interfaz de soportes:**

- Placa de número: negra con letras blancas (España, Francia) o blanca con letras negras (Reino Unido).
- *Mastschild* alemán blanco-rojo-blanco (señal absoluta) o con triángulo amarillo (señal de varios tramos).
- Placa francesa «Nf» (señal no franqueable) con œilleton blanco.
- Escalera y plataforma de mantenimiento.

## Viabilidad técnica en Create 6

El ámbar es viable sin mixins: Create 6.0.8 ya calcula qué señales cierran la sección siguiente, y basta con leer si alguna está en rojo.

**Cómo funciona la señal de Create (verificado en el código de 6.0.8):**

- `SignalBoundary` es el punto de la vía; guarda las cabezas de cada lado (`blockEntities`), el estado de cada lado (`cachedStates`: RED, YELLOW, GREEN, INVALID) y el grupo de sección (`groups`).
- `tickState()` pone RED si la sección está ocupada, reservada o forzada por redstone; si no, GREEN.
- Las señales de cruce (*cross signal*) ya usan YELLOW: llaman a `SignalPropagator.collectChainedSignals()`, que recorre la sección y devuelve las señales que la cierran. Amarillo significa allí «algunas salidas libres, otras no».

**Cómo lo hace este mod:**

1. La cabeza nueva hereda de `SignalBlock` / `SignalBlockEntity`, así que Create la trata como una señal normal: enlace a la vía con el ítem, llave para cambiar entrada/cruce, redstone y comparador.
2. Cada 4 ticks, en el servidor, si Create dice GREEN se miran las señales siguientes (lista cacheada 5 s). Si alguna con cabeza en ese sentido está en RED, el aspecto pasa a ÁMBAR.
3. El aspecto (APAGADO, ROJO, ÁMBAR, VERDE) se sincroniza al cliente y el renderer enciende los focos asignados a ese aspecto.

**Límites a tener en cuenta:**

- Si la sección siguiente se bifurca, basta con que **una** salida esté en rojo para dar ámbar. Es lo conservador.
- Una señal siguiente sin cabeza en ese sentido no cuenta, igual que en Create.
- El doble amarillo británico (mirar dos señales por delante) es posible con la misma técnica, pero queda para después.
- Dependemos de clases internas de Create (`SignalBoundary`, `SignalPropagator`). El rango de versiones del mod se fija a `[6.0.8, 6.1)`.

## Fuentes

**Normativa y descripciones consultadas**

- [Norma ADIF NAS 831, Señalización](https://www.adif.es/documents/20124/31711511/NAS831_ED2_FC1.pdf/835ce903-72ab-3792-667d-95527610201b?t=1715695640147): orden de colores verde, rojo, blanco, azul, amarillo. El PDF bloquea la descarga directa; el orden se ha comprobado con las fotos.
- [Catálogo Oficial de Señales de Circulación Ferroviaria, Orden FOM/2015/2016 (BOE)](https://www.boe.es/buscar/doc.php?id=BOE-A-2017-556): norma oficial española, para consultar al modelar.
- [¿Cómo funcionan los trenes? — Señales fijas fundamentales](https://www.comofuncionanlostrenes.es/senales/): aspectos españoles (vía libre, anuncio de parada, rebase autorizado…).
- [Ks-Signalsystem (Wikipedia DE)](https://de.wikipedia.org/wiki/Ks-Signalsystem): disposición de los focos Ks y *Mastschild*.
- [Signalisation ferroviaire en France (Wikipedia FR)](https://fr.wikipedia.org/wiki/Signalisation_ferroviaire_en_France): *cibles*, *carré*, *carré violet*, œilleton.
- [Spoorwegsein (Wikipedia NL)](https://nl.wikipedia.org/wiki/Spoorwegsein): rojo siempre abajo, orden variable de amarillo y verde.
- [Código de Create, rama mc1.20.1/dev](https://github.com/Creators-of-Create/Create/tree/mc1.20.1/dev/src/main/java/com/simibubi/create/content/trains/signal): `SignalBoundary` y `SignalPropagator`.

**Fotos (Wikimedia Commons)**

- España: [4N-II](https://commons.wikimedia.org/wiki/File:Asturias_rail_june_1999_81.jpg) · [S2 Santander](https://commons.wikimedia.org/wiki/File:J22_787_Bf_Santander_FEVE,_Zwsig_S2.jpg) · [4 focos](https://commons.wikimedia.org/wiki/File:Four-color_spanish_railway_signal.jpg) · [S1-2 Chamartín](https://commons.wikimedia.org/wiki/File:Se%C3%B1al_S1-2_de_Madrid-Chamart%C3%ADn.jpg) · [baja S2-2](https://commons.wikimedia.org/wiki/File:S03_231_Zwergsignal_S2%E2%80%932.jpg) · [baja S1-3](https://commons.wikimedia.org/wiki/File:Hueneja_estacion_2.jpg)
- Francia: [avertissement](https://commons.wikimedia.org/wiki/File:Signal_sncf_avertissement.jpg) · [carré](https://commons.wikimedia.org/wiki/File:Signal_sncf_carre.jpg) · [carré violet](https://commons.wikimedia.org/wiki/File:Luminous_carr%C3%A9_violet.jpg)
- Alemania: [Ks varios tramos](https://commons.wikimedia.org/wiki/File:Ks-Mehrabschnittssignal.jpg) · [esquema Ks](<https://commons.wikimedia.org/wiki/File:Ks-Mehrabschnittssignalschirm_(voll_ausgeleuchtet).png>) · [Ks en muro, Leipzig](<https://commons.wikimedia.org/wiki/File:J21537_Bf_Leipzig_Hbf_(unten),_Zwsig_Q102.jpg>) · [enana Sh](https://commons.wikimedia.org/wiki/File:Bahnhof_Bad_Aibling,_Schotterzwerg,_1.jpeg)
- Reino Unido: [4 aspectos LED](https://commons.wikimedia.org/wiki/File:Four-aspect_LED_signal_TQ3264_S37.jpg) · [B39 Bristol](https://commons.wikimedia.org/wiki/File:BristolTMsignals-B39-greenUR.jpg) · [ground position light](https://commons.wikimedia.org/wiki/File:UK_Ground_Position_Light_Signal_-_Shunt_Signal_-_Aspect_Chart.svg)
- Italia: [discos](https://commons.wikimedia.org/wiki/File:Different_red_italian_railway_signals.jpg) · [cajas Bologna](https://commons.wikimedia.org/wiki/File:Bologna_Cle_segnale_di_partenza_2012a.jpg) · [baja](https://commons.wikimedia.org/wiki/File:Low_shunting_signal_with_Stop_limit.jpg)
- Países Bajos: [pórtico](<https://commons.wikimedia.org/wiki/File:Hoezo_veel_verkeersborden-_(8641099126).jpg>) · [dwergsein 366](https://commons.wikimedia.org/wiki/File:Dwergsein_366_bij_Amsterdam_CS_2024.jpg)
