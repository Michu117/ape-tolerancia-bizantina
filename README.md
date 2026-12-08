# Tolerancia a Fallas Bizantinas (BFT) – Consenso entre microservicios

Simulación en Java de un **consenso tolerante a fallas bizantinas** entre los microservicios de un sistema distribuido. Práctica 11 de Sistemas Distribuidos (UNL).

Los nodos del consenso son los 5 microservicios del agregador de noticias [newsproject](https://github.com/tandazodev/newsproject) (Trabajo Final de la Unidad 1). El programa consulta qué microservicios están activos, elige un coordinador entre ellos con el **Algoritmo Bully** de la Práctica 10 y luego ese coordinador recopila los votos de los nodos sobre una decisión. Todo se compila y se ejecuta con Docker, así que no hace falta tener Java ni Maven instalados.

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
    │   └── ResultadoRonda.java
    ├── resultados/           # Archivos que genera el programa
    ├── pom.xml
    ├── Dockerfile
    ├── docker-compose.yml
    ├── .dockerignore
    └── .gitignore
```

## Requisitos

- Docker
- Docker Compose
- newsproject levantado (`docker compose up -d` en su carpeta), con el gateway en `http://localhost:8080`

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

docker compose down                  # Limpia la red y los contenedores
```

Si el gateway no responde, el programa muestra `Levanta newsproject primero: docker compose up -d en la carpeta newsproject` y termina.

Los modos `parte3`, `parte4` y `todo` quedan reservados para el siguiente avance.

## Código

### Clases de la Práctica 10

`Proceso`, `TipoMensaje`, `Red` y `Bully` se reutilizan de la Práctica 10. Solo se agregó lo necesario:

- **`Proceso`**: los atributos `nombre` (el microservicio que representa) y `bizantino` (si el nodo puede mentir; se usa en el siguiente avance), un constructor con nombre y `etiqueta()`, que devuelve por ejemplo `P5 Notificaciones`.
- **`TipoMensaje`**: el mensaje `VOTO`.
- **`Red`**: `enviarVoto(origen, destino, voto)`, que cuenta, demora e imprime un voto igual que los demás mensajes:
  ```
  [01] VOTO  P1 -> P5 : SI
  ```
- **`Bully`**: sin cambios. Elige como coordinador al nodo activo de mayor ID.

### `EstadoNewsproject.java`

- `consultar()`: hace `GET GATEWAY_URL/api/status` con `java.net.http.HttpClient` y lee el estado de cada microservicio con una expresión regular (sin librerías de JSON). Devuelve `ok` o `down` por microservicio.
- `crearProcesos(estados)`: crea P1 a P5 con el nombre del microservicio. Un nodo está activo si su estado es `ok`.

### `Voto.java`

Enum con los dos votos posibles: `SI` y `NO`.

### `Consenso.java`

- `toleranciaF(n)` y `quorum(n)`: calculan `f` y `q` (ver la regla abajo).
- `decidir(votos, n)`: cuenta los votos que recibió un nodo y devuelve `SI`, `NO` o `SIN_DECISION` según el quórum.
- `votoDe(origen, destino)`: el voto que un nodo envía a otro. Como la transacción es válida, un nodo honesto vota `SI`.
- `votar(nodos, receptores, coordinador, red)`: cada nodo activo envía su voto a cada receptor por la red; cada receptor suma su propio voto y aplica el quórum. La decisión final es la del coordinador. También revisa que los nodos honestos coincidan y anota las inconsistencias.

### `ResultadoRonda.java`

`record` con el resultado de una votación: los votos que recibió cada nodo, la decisión de cada uno, la decisión final, si hubo consenso entre los honestos y las inconsistencias detectadas.

### `Main.java`

- `parte1()`: consulta newsproject y muestra el estado de cada nodo, ejecuta Bully iniciado por P1 mostrando los mensajes, verifica que el coordinador esté activo y guarda el registro en `resultados/parte1_coordinador.txt`.
- `parte2()`: con los nodos activos (mínimo 4) vota la decisión **"Aprobar transacción: publicar una noticia clasificada"**. El coordinador elegido por Bully recopila los votos y aplica el quórum.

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

## Ejemplo de salida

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
