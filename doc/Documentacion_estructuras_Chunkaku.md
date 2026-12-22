# Chunkaku --- Documentación de las estructuras de datos

Este documento explica las estructuras de datos utilizadas por
`ChunkQueueManager` para organizar la consulta y generación de chunks
por jugador.

## 1. Visión general

Chunkaku divide el trabajo en dos fases:

1.  **Consulta del disco:** comprobar si el chunk ya está guardado y
    generado.
2.  **Generación:** solicitar al servidor la generación de los chunks
    que todavía no están generados.

El trabajo se organiza por jugador para repartir las tareas mediante un
sistema **round-robin**. El UUID identifica al jugador de forma estable,
incluso si cambia su nombre o se desconecta.

## 2. Mapas (`Map`)

Un `Map<K, V>` almacena parejas de clave y valor. En Chunkaku se utiliza
para relacionar jugadores o chunks con información asociada.

### 2.1. `COLAS` --- Chunks pendientes de consultar

``` java
private static final Map<UUID, Queue<ChunkTask>> COLAS =
        new HashMap<>();
```

Relaciona el UUID de cada jugador con una cola de chunks que todavía
deben comprobarse en el disco.

Ejemplo conceptual:

``` text
COLAS
├── UUID_A -> [Chunk1, Chunk2, Chunk3]
├── UUID_B -> [Chunk4, Chunk5]
└── UUID_C -> [Chunk6]
```

Cada jugador tiene su propia cola. Cuando se procesa una tarea, se
extrae de su cola y se inicia la consulta correspondiente.

### 2.2. `LISTOS` --- Chunks pendientes de generar

``` java
private static final Map<UUID, Queue<ChunkTask>> LISTOS =
        new HashMap<>();
```

Relaciona el UUID de cada jugador con los chunks que ya han pasado la
comprobación del disco y que necesitan generarse.

Ejemplo:

``` text
LISTOS
├── UUID_A -> [Chunk7, Chunk8]
├── UUID_B -> [Chunk9]
└── UUID_C -> [Chunk10, Chunk11]
```

Cuando la lectura del disco indica que un chunk no está generado, la
tarea se añade a la cola de `LISTOS` del jugador al que pertenece.

### 2.3. `EN_PROCESO` --- Generaciones solicitadas

``` java
private static final Map<ChunkTask, Integer> EN_PROCESO =
        new HashMap<>();
```

Registra los chunks cuya generación ya se ha solicitado al servidor.

-   **Clave (`ChunkTask`):** identifica la tarea y el chunk.
-   **Valor (`Integer`):** tick del servidor en el que se solicitó la
    generación.

Ejemplo:

``` text
EN_PROCESO
├── Chunk(10, 20) -> Tick 5000
├── Chunk(11, 20) -> Tick 5010
└── Chunk(12, 20) -> Tick 5020
```

`revisarEnProceso()` consulta esta estructura para comprobar si el chunk
ya está cargado o si ha superado el tiempo máximo de espera
(`TIMEOUT_TICKS`).

A diferencia de `COLAS` y `LISTOS`, este mapa no está organizado por
jugador: registra las generaciones activas de forma global.

### 2.4. `ULTIMAS_POSICIONES` --- Últimas posiciones procesadas

``` java
private static final Map<UUID, PlayerCenter> ULTIMAS_POSICIONES =
        new HashMap<>();
```

Relaciona el UUID del jugador con el último centro de búsqueda que
Chunkaku ha procesado.

`PlayerCenter` contiene:

-   `dimension`: dimensión del jugador.
-   `x`: coordenada X del chunk central.
-   `z`: coordenada Z del chunk central.
-   `radio`: radio de chunks utilizado.

Ejemplo:

``` text
ULTIMAS_POSICIONES
├── UUID_A -> (Overworld, 100, 200, radio 16)
├── UUID_B -> (Overworld, 300, 400, radio 16)
└── UUID_C -> (Nether, 50, 60, radio 16)
```

Se compara la posición actual con la última posición procesada. Si no ha
cambiado ni la posición ni el radio, no hace falta volver a encolar esa
zona.

**Importante:** guarda la última posición procesada por Chunkaku, no
necesariamente la posición exacta del jugador en cada tick.

## 3. Colas (`Queue`)

Una `Queue` almacena elementos en orden de entrada. En estas colas se
utiliza el comportamiento FIFO (*First In, First Out*): normalmente, el
primer elemento añadido es el primero que se extrae.

### 3.1. `TURNOS_CONSULTA`

``` java
private static final Queue<UUID> TURNOS_CONSULTA =
        new ArrayDeque<>();
```

Es una cola global de UUID. Indica qué jugadores tienen pendiente una
oportunidad para consultar un chunk del disco.

Ejemplo:

``` text
TURNOS_CONSULTA
[A, B, C]
```

El sistema extrae al primer jugador, procesa una tarea de su cola
`COLAS` y, si todavía tiene tareas, lo vuelve a colocar al final.

### 3.2. `TURNOS_GENERACION`

``` java
private static final Queue<UUID> TURNOS_GENERACION =
        new ArrayDeque<>();
```

También es una cola global de UUID, pero organiza los turnos para
solicitar generaciones.

El jugador seleccionado aporta una tarea de su cola `LISTOS`. Si todavía
tiene chunks pendientes, vuelve al final de la cola de turnos.

### 3.3. Diferencia entre las colas de tareas y las colas de turnos

  -----------------------------------------------------------------------
  Estructura              Qué almacena            Para qué sirve
  ----------------------- ----------------------- -----------------------
  `COLAS`                 `ChunkTask`, separadas  Tareas pendientes de
                          por UUID                consultar en disco

  `LISTOS`                `ChunkTask`, separadas  Tareas pendientes de
                          por UUID                generar

  `TURNOS_CONSULTA`       UUID                    Orden de turnos para
                                                  consultar

  `TURNOS_GENERACION`     UUID                    Orden de turnos para
                                                  generar
  -----------------------------------------------------------------------

Las dos primeras son mapas que contienen una cola por jugador. Las dos
últimas son colas globales que contienen identificadores de jugadores.

## 4. Conjuntos (`Set`)

Un `Set` almacena elementos únicos. Si se intenta añadir un elemento que
ya existe, no se crea un duplicado.

### 4.1. `EN_TURNO_CONSULTA`

``` java
private static final Set<UUID> EN_TURNO_CONSULTA =
        new HashSet<>();
```

Evita que un mismo UUID aparezca varias veces en `TURNOS_CONSULTA`.

Cuando se registra un turno:

``` java
if (EN_TURNO_CONSULTA.add(uuid)) {
    TURNOS_CONSULTA.add(uuid);
}
```

`add()` devuelve `true` si el UUID no estaba en el conjunto. Si ya
estaba, devuelve `false` y no se vuelve a añadir a la cola de turnos.

### 4.2. `EN_TURNO_GENERACION`

``` java
private static final Set<UUID> EN_TURNO_GENERACION =
        new HashSet<>();
```

Cumple la misma función que `EN_TURNO_CONSULTA`, pero para
`TURNOS_GENERACION`.

### 4.3. `REGISTRADOS`

``` java
private static final Set<ChunkKey> REGISTRADOS =
        new HashSet<>();
```

Guarda las claves de los chunks que Chunkaku ya tiene registrados en su
flujo de trabajo.

Sirve para evitar que un mismo chunk se añada varias veces, por ejemplo,
si las zonas de dos jugadores se solapan.

`ChunkKey` está compuesto por:

-   La dimensión (`ResourceKey<Level>`).
-   La posición del chunk codificada como `long`.

Incluir la dimensión evita confundir chunks con las mismas coordenadas
en dimensiones diferentes.

## 5. Cómo encajan todas las estructuras

El recorrido general de una tarea es el siguiente:

``` text
                 ACTUALIZAR POSICIONES
                          |
                          v
               Encolar chunks por jugador
                          |
                          v
                COLAS (por jugador)
                          |
                          v
                TURNOS_CONSULTA
                          |
                          v
                  Consultar disco
                     /        \
                    /          \
          Ya generado          No generado
               |                    |
               v                    v
       Se contabiliza          LISTOS (por jugador)
       como omitido                   |
                                     v
                            TURNOS_GENERACION
                                     |
                                     v
                            Solicitar generación
                                     |
                                     v
                                EN_PROCESO
                                     |
                                     v
                           Revisar si termina
```

Durante el recorrido:

-   `REGISTRADOS` evita registrar el mismo chunk más de una vez.
-   `EN_TURNO_CONSULTA` evita duplicar jugadores en la cola de consulta.
-   `EN_TURNO_GENERACION` evita duplicar jugadores en la cola de
    generación.
-   `ULTIMAS_POSICIONES` evita reconstruir continuamente la misma zona.
-   `EN_PROCESO` permite controlar las generaciones ya solicitadas.

## 6. ¿Qué significa round-robin en Chunkaku?

Round-robin consiste en repartir las oportunidades de trabajo por
turnos.

Ejemplo con tres jugadores:

``` text
Turnos iniciales: [A, B, C]

1. Se procesa un chunk de A -> [B, C, A]
2. Se procesa un chunk de B -> [C, A, B]
3. Se procesa un chunk de C -> [A, B, C]
4. Se procesa un chunk de A -> [B, C, A]
```

Si un jugador se queda sin tareas, no vuelve a registrarse en los turnos
hasta que tenga trabajo pendiente.

Chunkaku aplica este mecanismo por separado a las consultas del disco y
a las solicitudes de generación.

**El round-robin reparte oportunidades entre jugadores; no garantiza que
todos completen exactamente el mismo número de chunks por segundo.** El
límite de trabajos simultáneos, el tiempo de respuesta del disco y la
carga del servidor también influyen.

## 7. Diferencias entre `Map`, `Queue` y `Set`

  -----------------------------------------------------------------------
  Tipo                    Concepto                Operaciones habituales
  ----------------------- ----------------------- -----------------------
  `Map`                   Relaciona una clave con `put()`, `get()`,
                          un valor                `remove()`

  `Queue`                 Cola de elementos en    `add()`, `poll()`,
                          orden                   `peek()`

  `Set`                   Conjunto de elementos   `add()`, `contains()`,
                          únicos                  `remove()`
  -----------------------------------------------------------------------

### Ejemplos del proyecto

Obtener o crear la cola de un jugador:

``` java
Queue<ChunkTask> cola = COLAS.computeIfAbsent(
        uuid,
        k -> new ArrayDeque<>()
);
```

-   Si el UUID ya existe en `COLAS`, devuelve su cola.
-   Si no existe, crea una `ArrayDeque`, la guarda asociada al UUID y la
    devuelve.

Añadir una tarea:

``` java
cola.add(tarea);
```

Extraer la siguiente tarea:

``` java
ChunkTask tarea = cola.poll();
```

Comprobar si un chunk ya está registrado:

``` java
if (REGISTRADOS.add(tarea.key())) {
    cola.add(tarea);
}
```

La tarea solo se añade a la cola si la clave del chunk no estaba
registrada.

## 8. Resumen de estructuras

  -------------------------------------------------------------------------------
  Nombre                  Tipo                            Contenido principal
  ----------------------- ------------------------------- -----------------------
  `COLAS`                 `Map<UUID, Queue<ChunkTask>>`   Chunks por consultar,
                                                          separados por jugador

  `LISTOS`                `Map<UUID, Queue<ChunkTask>>`   Chunks por generar,
                                                          separados por jugador

  `TURNOS_CONSULTA`       `Queue<UUID>`                   Jugadores que esperan
                                                          turno de consulta

  `TURNOS_GENERACION`     `Queue<UUID>`                   Jugadores que esperan
                                                          turno de generación

  `EN_TURNO_CONSULTA`     `Set<UUID>`                     Jugadores ya
                                                          registrados en turnos
                                                          de consulta

  `EN_TURNO_GENERACION`   `Set<UUID>`                     Jugadores ya
                                                          registrados en turnos
                                                          de generación

  `REGISTRADOS`           `Set<ChunkKey>`                 Chunks registrados para
                                                          evitar duplicados

  `EN_PROCESO`            `Map<ChunkTask, Integer>`       Generaciones
                                                          solicitadas y tick de
                                                          inicio

  `ULTIMAS_POSICIONES`    `Map<UUID, PlayerCenter>`       Último centro de
                                                          búsqueda procesado por
                                                          jugador
  -------------------------------------------------------------------------------

------------------------------------------------------------------------

**Idea principal:** los mapas organizan la información, las colas
establecen el orden de trabajo y los conjuntos impiden duplicados.
Juntos permiten separar las fases de consulta y generación y repartir
las tareas entre los jugadores.
