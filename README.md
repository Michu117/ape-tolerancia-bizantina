# Tolerancia a Fallas Bizantinas (BFT) – Consenso entre microservicios

Simulación en Java de un **consenso tolerante a fallas bizantinas** entre los microservicios de un sistema distribuido. Práctica 11 de Sistemas Distribuidos (UNL).

Los nodos del consenso son los 5 microservicios del agregador de noticias [newsproject](https://github.com/tandazodev/newsproject) (Trabajo Final de la Unidad 1). El programa consulta qué microservicios están activos, elige un coordinador entre ellos con el **Algoritmo Bully** de la Práctica 10 y luego ese coordinador recopila los votos de los nodos sobre una decisión. Después se convierten algunos nodos en **bizantinos** (mienten y dicen cosas distintas a cada nodo) para ver cuándo el sistema sigue llegando a consenso y cuándo no. Todo se compila y se ejecuta con Docker, así que no hace falta tener Java ni Maven instalados.

| ID | Nodo (microservicio) |
|---|---|
| P1 | Ingesta |
| P2 | Clasificación |
| P3 | Búsqueda |
| P4 | Usuarios |
| P5 | Notificaciones |

**newsproject no se modifica.** Está incluido en este repositorio como **submódulo de git** (carpeta `newsproject/`, apuntando al repositorio original), así que no se copia su código: solo se levanta y se consulta su endpoint público `GET /api/status`, que indica si cada microservicio está `ok` o `down`.

## Estructura

```
ape-tolerancia-bizantina/
├── README.md
├── capturas/                 # Capturas de cada parte de la práctica
├── newsproject/              # Submódulo: agregador de noticias (Trabajo Final U1)
└── Practica_BFT/
    ├── src/main/java/
    │   ├── Main.java
    │   ├── Proceso.java
    │   ├── TipoMensaje.java
    │   ├── Red.java
    │   ├── Bully.java
    │   ├── EstadoNewsproject.java
    │   ├── Voto.java
    │   ├── Consenso.java
    │   ├── ResultadoRonda.java
    │   └── Graficos.java
    ├── resultados/           # Archivos que genera el programa (TXT, CSV y gráficos)
    ├── pom.xml
    ├── Dockerfile
    ├── docker-compose.yml
    ├── .dockerignore
    └── .gitignore
```

## Requisitos

- Docker
- Docker Compose
- newsproject levantado (`docker compose up -d` en su carpeta), con el gateway en `http://localhost:8080` (para `parte1`, `parte2`, `parte3` y `todo`; `parte4` es solo simulación)

## Ejecución

Clonar con el submódulo (o, si ya se clonó, `git submodule update --init`):

```bash
git clone --recurse-submodules <url-del-repositorio>
```

Levantar newsproject (la primera vez, crear su `.env` a partir de `.env.example`):

```bash
cd newsproject
cp .env.example .env        # completar JWT_SECRET, ADMIN_EMAIL, ADMIN_PASSWORD y RABBITMQ_MONITOR_PASS
docker compose up -d --build
docker compose ps           # esperar a que los servicios estén healthy
```

Para actualizar newsproject a la última versión: `git submodule update --remote newsproject`.

Luego, desde la carpeta `Practica_BFT`:

```bash
cd Practica_BFT
docker compose build

docker compose run --rm bft parte1   # Estado de newsproject y elección del coordinador con Bully
docker compose run --rm bft parte2   # Consenso simple: votación y quórum
docker compose run --rm bft parte3   # P1 y P2 bizantinos: 5 rondas de consenso
docker compose run --rm bft parte4   # Comparación con 0, 1, 2 (y 3) bizantinos, N = 5 y N = 7, y gráficos
docker compose run --rm bft todo     # Las cuatro partes seguidas (modo por defecto)

docker compose down                  # Limpia la red y los contenedores
```

Archivos que genera en `Practica_BFT/resultados/`:

| Archivo | Contenido |
|---|---|
| `parte1_coordinador.txt` | Fecha, estado de cada nodo y coordinador elegido |
| `parte3_rondas.csv` | Hoja de registro: votos recibidos por nodo, decisión de cada nodo, confirmaciones, decisión final e inconsistencias de cada ronda |
| `parte4_comparacion.csv` | Resultados de cada escenario de la Parte 4 |
| `graficos/consenso_por_bizantinos.png` | % de rondas con consenso honesto según el número de bizantinos |
| `graficos/rondas_sin_consenso.png` | Rondas sin consenso en cada escenario |

Si el gateway no responde, el programa muestra `Levanta newsproject primero: docker compose up -d en la carpeta newsproject` y termina.

Los nodos bizantinos eligen sus votos con `new Random(11)`, así que cada ejecución da exactamente los mismos resultados.

## Código

### Clases de la Práctica 10

`Proceso`, `TipoMensaje`, `Red` y `Bully` se reutilizan de la Práctica 10. Solo se agregó lo necesario:

- **`Proceso`**: los atributos `nombre` (el microservicio que representa) y `bizantino` (si el nodo miente en la votación), un constructor con nombre y `etiqueta()`, que devuelve por ejemplo `P5 Notificaciones`.
- **`TipoMensaje`**: los mensajes `VOTO` y `CONFIRMACION`.
- **`Red`**: `enviarVoto(origen, destino, voto)` y `enviarConfirmacion(origen, destino, decision)`, que cuentan, demoran e imprimen el mensaje igual que los demás:
  ```
  [01] VOTO  P1 -> P5 : SI
  ```
  Además, `new Red(mostrar, false)` no aplica la latencia: la Parte 4 simula 140 rondas sin esperar.
- **`Bully`**: sin cambios. Elige como coordinador al nodo activo de mayor ID.

### `EstadoNewsproject.java`

- `consultar()`: hace `GET GATEWAY_URL/api/status` con `java.net.http.HttpClient` y lee el estado de cada microservicio con una expresión regular (sin librerías de JSON). Devuelve `ok` o `down` por microservicio.
- `crearProcesos(estados)`: crea P1 a P5 con el nombre del microservicio. Un nodo está activo si su estado es `ok`.

### `Voto.java`

Enum con los dos votos posibles: `SI` y `NO`.

### `Consenso.java`

- `toleranciaF(n)` y `quorum(n)`: calculan `f` y `q` (ver la regla abajo).
- `decidir(votos, n)`: cuenta los votos que recibió un nodo y devuelve `SI`, `NO` o `SIN_DECISION` según el quórum.
- `votoDe(origen, destino)`: el voto que un nodo envía a otro. Como la transacción es válida, un nodo honesto vota `SI` a todos. **Un nodo bizantino elige `SI` o `NO` al azar para cada destino**, así que a unos les dice SI y a otros NO.
- `confirmacionDe(nodo, decisionLocal)`: lo que un nodo le confirma al coordinador. El honesto envía la decisión que calculó; el bizantino envía `SI` o `NO` al azar.
- `votar(nodos, receptores, coordinador, red)` (Parte 2): cada nodo activo envía su voto al coordinador, que suma el suyo y aplica el quórum.
- `ronda(nodos, coordinador, red)` (Partes 3 y 4): una ronda completa de consenso BFT:
  1. **Votación:** cada nodo envía su voto a todos los demás.
  2. **Decisión local:** cada honesto aplica el quórum con los votos recibidos más el suyo.
  3. **Confirmación:** cada nodo envía su decisión al coordinador.
  4. **Coordinador:** la decisión final es la que tenga al menos `q` confirmaciones (`APROBADA` o `RECHAZADA`); si ninguna llega, **SIN CONSENSO**. También marca los nodos que se apartaron de la mayoría.
  5. **Observador:** revisa si todos los honestos decidieron lo mismo (consenso honesto) y qué nodos enviaron votos distintos a distintos destinos (comportamiento bizantino).

El generador al azar se crea con semilla fija (`new Random(11)`) y se pasa al constructor de `Consenso`.

### `ResultadoRonda.java`

`record` con el resultado de una ronda: los votos que recibió cada nodo, la decisión local de cada honesto, las confirmaciones enviadas al coordinador, la decisión final, si hubo consenso entre los honestos, las inconsistencias detectadas y los nodos que se apartaron de la mayoría.

### `Graficos.java`

Genera con **JFreeChart** los dos gráficos de barras de la Parte 4 (PNG de 800×500, en `resultados/graficos/`): el % de rondas con consenso honesto según el número de bizantinos (una serie para N = 5 y otra para N = 7) y las rondas sin consenso por escenario (en azul los que cumplen N ≥ 3f+1 y en naranja los que no).

### `Main.java`

- `parte1()`: consulta newsproject y muestra el estado de cada nodo, ejecuta Bully iniciado por P1 mostrando los mensajes, verifica que el coordinador esté activo y guarda el registro en `resultados/parte1_coordinador.txt`.
- `parte2()`: con los nodos activos (mínimo 4) vota la decisión **"Aprobar transacción: publicar una noticia clasificada"**. El coordinador elegido por Bully recopila los votos y aplica el quórum.
- `parte3()`: marca como bizantinos a **P1 Ingesta y P2 Clasificación** (los de ID más bajo), ejecuta 5 rondas mostrando los votos recibidos, las confirmaciones, la decisión final y las inconsistencias, imprime un resumen y guarda `resultados/parte3_rondas.csv`.
- `parte4()`: solo simulación. Ejecuta 20 rondas por escenario (N = 5 con 0, 1 y 2 bizantinos; N = 7, sumando **P6 API Gateway** y **P7 Frontend**, con 0, 1, 2 y 3), muestra la tabla, guarda `resultados/parte4_comparacion.csv` y genera los gráficos.
- `todo`: ejecuta las cuatro partes seguidas.

### Supuesto: el coordinador es honesto

En todos los escenarios el coordinador es el nodo de mayor ID (lo elige Bully) y los bizantinos son los de ID más bajo, así que **el coordinador siempre es honesto**. Si el coordinador fuera bizantino podría anunciar una decisión falsa; los protocolos BFT reales (por ejemplo PBFT) lo resuelven cambiando de líder (*view change*) cuando los demás detectan que miente, algo que queda fuera de esta práctica.

## Regla de decisión (quórum)

- `f = (N − 1) / 3` (división entera): máximo de nodos bizantinos que el sistema tolera.
- `q = N − f`: votos iguales necesarios para decidir.
- Un nodo decide **SI** con al menos `q` votos SI (contando el suyo), **NO** con al menos `q` votos NO, y **SIN DECISIÓN** si no llega a ninguno.

| N | f | q |
|---|---|---|
| 4 | 1 | 3 |
| 5 | 1 | 4 |
| 7 | 2 | 5 |

Para tolerar `f` nodos bizantinos hacen falta al menos `3f + 1` nodos: los honestos tienen que poder ganar la votación aunque `f` nodos mientan y otros `f` no lleguen a responder. Con 5 nodos, `3f + 1 ≤ 5` solo se cumple con `f = 1`; para tolerar 2 bizantinos se necesitarían 7 nodos.

## Ejemplos de salida

Modo `parte2`:

```
=== Parte 2: Consenso simple ===
Decisión a votar: Aprobar transacción (publicar una noticia clasificada)
Nodos: P1 Ingesta, P2 Clasificación, P3 Búsqueda, P4 Usuarios, P5 Notificaciones
Coordinador: P5 Notificaciones | N = 5, f = 1, quórum = 4

[01] VOTO  P1 -> P5 : SI
[02] VOTO  P2 -> P5 : SI
[03] VOTO  P3 -> P5 : SI
[04] VOTO  P4 -> P5 : SI
     P5 (voto propio) : SI

Votos recopilados por P5: SI = 5, NO = 0
Decisión final: APROBADA
```

Modo `parte3` (una de las 5 rondas y el resumen):

```
--- Ronda 3 ---
Votos recibidos:
  P1 Ingesta (bizantino)       recibió: P2=NO P3=SI P4=SI P5=SI
  P2 Clasificación (bizantino) recibió: P1=NO P3=SI P4=SI P5=SI
  P3 Búsqueda                  recibió: P1=SI P2=NO P4=SI P5=SI (+ propio SI) -> SI=4 NO=1 -> decide SI
  P4 Usuarios                  recibió: P1=SI P2=NO P3=SI P5=SI (+ propio SI) -> SI=4 NO=1 -> decide SI
  P5 Notificaciones            recibió: P1=SI P2=NO P3=SI P4=SI (+ propio SI) -> SI=4 NO=1 -> decide SI
Confirmaciones al coordinador: P1=SI P2=SI P3=SI P4=SI P5=SI
Decisión final: APROBADA
Inconsistencias:
  - P1 envió SI a P3, P4, P5 y NO a P2
Nodos que se apartaron de la mayoría: ninguno
Consenso entre honestos: SÍ
...
=== Resumen de las 5 rondas ===
Rondas con consenso honesto:   2/5
Rondas APROBADAS:              1/5
Rondas sin consenso:           4/5
Rondas con inconsistencias:    5/5
```

Modo `parte4`:

```
N | f | Quórum | Bizantinos | N>=3f+1 | Consenso honesto | Aprobadas | Sin consenso | Con inconsistencias
5 | 1 |      4 |          0 | Sí      | 20/20 (100%)     |        20 |            0 |                   0
5 | 1 |      4 |          1 | Sí      | 20/20 (100%)     |        20 |            0 |                  18
5 | 1 |      4 |          2 | No      |  4/20 ( 20%)     |         5 |           15 |                  20
7 | 2 |      5 |          0 | Sí      | 20/20 (100%)     |        20 |            0 |                   0
7 | 2 |      5 |          1 | Sí      | 20/20 (100%)     |        20 |            0 |                  20
7 | 2 |      5 |          2 | Sí      | 20/20 (100%)     |        20 |            0 |                  20
7 | 2 |      5 |          3 | No      | 11/20 ( 55%)     |        13 |            7 |                  20
```

## Análisis de resultados

- **Dentro del límite N ≥ 3f + 1** (N = 5 con 0 o 1 bizantino; N = 7 con 0, 1 o 2) la mayoría honesta alcanza el consenso en el 100 % de las rondas y la transacción se aprueba siempre: cada honesto recibe al menos `q` votos SI de los honestos, aunque los bizantinos voten NO, y el coordinador recibe al menos `q` confirmaciones SI.
- Los bizantinos siguen dejando rastro (inconsistencias: votos distintos a distintos nodos y confirmaciones falsas), pero **no logran cambiar la decisión**.
- **Fuera del límite** (N = 5 con 2 bizantinos; N = 7 con 3) los honestos ya no llegan solos al quórum: el resultado depende de lo que inventen los bizantinos, aparecen rondas sin consenso y los honestos pueden decidir cosas distintas entre sí.
- Por eso un sistema de 5 nodos solo tolera 1 nodo bizantino y uno de 7 tolera 2: para tolerar `f` fallas arbitrarias hacen falta al menos `3f + 1` nodos, mientras que para fallas por caída bastaría una mayoría simple (`2f + 1`).
