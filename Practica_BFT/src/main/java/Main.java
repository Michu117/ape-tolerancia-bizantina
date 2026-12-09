import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.stream.Collectors;

public class Main {

    // Carpeta donde el programa deja sus resultados (montada como volumen en Docker)
    static final Path RESULTADOS = Path.of("resultados");

    // Semilla fija para que los bizantinos se comporten igual en cada ejecución
    static final int SEMILLA = 11;
    static final int RONDAS_PARTE3 = 5;
    static final int RONDAS_PARTE4 = 20;

    public static void main(String[] args) {
        String modo = args.length > 0 ? args[0] : "todo";

        switch (modo) {
            case "parte1" -> parte1();
            case "parte2" -> parte2();
            case "parte3" -> parte3();
            case "parte4" -> parte4();
            case "todo" -> {
                parte1();
                System.out.println();
                parte2();
                System.out.println();
                parte3();
                System.out.println();
                parte4();
            }
            default -> {
                System.out.println("Modo desconocido: " + modo);
                System.out.println("Modos disponibles: parte1, parte2, parte3, parte4, todo");
            }
        }
    }

    // Consulta /api/status. Si el gateway no responde, avisa y termina sin traza de Java.
    static Map<String, String> consultarNewsproject() {
        try {
            return EstadoNewsproject.consultar();
        } catch (IOException | RuntimeException e) {
            System.out.println("No se pudo consultar " + EstadoNewsproject.urlGateway() + "/api/status");
            System.out.println("Levanta newsproject primero: docker compose up -d en la carpeta newsproject");
            System.exit(1);
            return null;
        }
    }

    static String listaIds(List<Proceso> procesos) {
        return procesos.stream().map(p -> "P" + p.id).collect(Collectors.joining(", "));
    }

    // Parte 1: estado de newsproject y elección del coordinador con Bully
    static void parte1() {
        System.out.println("=== Parte 1: Recuperación del escenario anterior ===");
        Map<String, String> estados = consultarNewsproject();
        List<Proceso> procesos = EstadoNewsproject.crearProcesos(estados);

        System.out.println("Estado de newsproject (GET /api/status):");
        StringBuilder estadoTexto = new StringBuilder();
        for (Proceso p : procesos) {
            String linea = String.format("  P%d %-15s %s", p.id, p.nombre, p.activo ? "ok" : "down");
            System.out.println(linea);
            estadoTexto.append(linea).append('\n');
        }

        // Bully (P10) entre los nodos activos, iniciado por P1
        System.out.println();
        System.out.println("Elección del coordinador con Bully (inicia P1):");
        Proceso iniciador = procesos.get(0);
        if (!iniciador.activo) {
            System.out.println("P1 Ingesta está caído: no puede iniciar la elección.");
            return;
        }
        Proceso coordinador = Bully.eleccion(procesos, iniciador, new Red(true), true);

        // Verificación: el coordinador debe estar activo
        List<Proceso> activos = procesos.stream().filter(p -> p.activo).toList();
        System.out.println();
        System.out.println("Coordinador elegido: " + coordinador.etiqueta()
                + (coordinador.activo ? " (activo)" : " (INACTIVO)"));
        System.out.println("Nodos para el consenso: " + listaIds(activos));

        // Registro en resultados/parte1_coordinador.txt
        String fecha = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        String registro = "Parte 1: Recuperación del escenario anterior\n"
                + "Fecha: " + fecha + "\n"
                + "Estado de newsproject (GET /api/status):\n" + estadoTexto
                + "Coordinador elegido: " + coordinador.etiqueta()
                + (coordinador.activo ? " (activo)" : " (inactivo)") + "\n"
                + "Nodos para el consenso: " + listaIds(activos) + "\n";
        guardar("parte1_coordinador.txt", registro);
    }

    // Parte 2: votación simple de "Aprobar transacción" recopilada por el coordinador
    static void parte2() {
        Map<String, String> estados = consultarNewsproject();
        List<Proceso> procesos = EstadoNewsproject.crearProcesos(estados);
        List<Proceso> nodos = procesos.stream().filter(p -> p.activo).toList();

        System.out.println("=== Parte 2: Consenso simple ===");
        if (nodos.size() < 4) {
            System.out.println("Se necesitan al menos 4 nodos activos y hay " + nodos.size() + ".");
            return;
        }

        // El coordinador es el mismo de la Parte 1 (Bully, sin mostrar los mensajes)
        Proceso coordinador = Bully.eleccion(procesos, nodos.get(0), new Red(false), false);
        int n = nodos.size();

        System.out.println("Decisión a votar: Aprobar transacción (publicar una noticia clasificada)");
        System.out.println("Nodos: " + nodos.stream().map(Proceso::etiqueta).collect(Collectors.joining(", ")));
        System.out.println("Coordinador: " + coordinador.etiqueta() + " | N = " + n
                + ", f = " + Consenso.toleranciaF(n) + ", quórum = " + Consenso.quorum(n));
        System.out.println();

        Consenso consenso = new Consenso(new Random(SEMILLA));
        ResultadoRonda r = consenso.votar(nodos, List.of(coordinador), coordinador, new Red(true));

        List<Voto> votos = new ArrayList<>(r.votosRecibidos().get(coordinador.id).values());
        long si = votos.stream().filter(v -> v == Voto.SI).count();
        System.out.println();
        System.out.println("Votos recopilados por P" + coordinador.id + ": SI = " + si + ", NO = " + (votos.size() - si));
        System.out.println("Decisión final: " + Consenso.textoFinal(r.decisionFinal()));
    }

    // Parte 3: P1 y P2 son bizantinos y se ejecutan 5 rondas de consenso
    static void parte3() {
        Map<String, String> estados = consultarNewsproject();
        List<Proceso> procesos = EstadoNewsproject.crearProcesos(estados);
        List<Proceso> nodos = procesos.stream().filter(p -> p.activo).toList();

        System.out.println("=== Parte 3: Introducción de fallas bizantinas ===");
        if (nodos.size() < 4) {
            System.out.println("Se necesitan al menos 4 nodos activos y hay " + nodos.size() + ".");
            return;
        }
        Proceso coordinador = Bully.eleccion(procesos, nodos.get(0), new Red(false), false);

        // Los dos nodos de ID más bajo son bizantinos (el coordinador, el de mayor ID, es honesto)
        nodos.get(0).bizantino = true;
        nodos.get(1).bizantino = true;
        int n = nodos.size();

        System.out.println("Decisión a votar: Aprobar transacción (publicar una noticia clasificada)");
        System.out.println("Nodos: " + nodos.stream().map(Proceso::etiqueta).collect(Collectors.joining(", ")));
        System.out.println("Bizantinos: " + nodos.stream().filter(p -> p.bizantino)
                .map(Proceso::etiqueta).collect(Collectors.joining(", ")));
        System.out.println("Coordinador (honesto): " + coordinador.etiqueta() + " | N = " + n
                + ", f = " + Consenso.toleranciaF(n) + ", quórum = " + Consenso.quorum(n)
                + " | " + RONDAS_PARTE3 + " rondas");

        Consenso consenso = new Consenso(new Random(SEMILLA));
        StringBuilder csv = new StringBuilder("ronda");
        for (Proceso p : nodos) csv.append(",votos_recibidos_P").append(p.id);
        for (Proceso p : nodos) csv.append(",decision_P").append(p.id);
        for (Proceso p : nodos) csv.append(",confirmacion_P").append(p.id);
        csv.append(",decision_final,consenso_honesto,nodos_apartados,inconsistencias\n");

        int conConsenso = 0, sinConsenso = 0, conInconsistencias = 0, aprobadas = 0;
        int anchoEtiqueta = nodos.stream().mapToInt(p -> etiquetaRonda(p).length()).max().orElse(0);

        for (int ronda = 1; ronda <= RONDAS_PARTE3; ronda++) {
            ResultadoRonda r = consenso.ronda(nodos, coordinador, new Red(false));
            System.out.println();
            System.out.println("--- Ronda " + ronda + " ---");
            System.out.println("Votos recibidos:");
            for (Proceso p : nodos) {
                Map<Integer, Voto> votos = r.votosRecibidos().get(p.id);
                String linea = String.format("  %-" + anchoEtiqueta + "s recibió: %s",
                        etiquetaRonda(p), votosTexto(votos, p.id));
                if (!p.bizantino) {
                    long si = votos.values().stream().filter(v -> v == Voto.SI).count();
                    linea += " (+ propio " + votos.get(p.id) + ") -> SI=" + si + " NO=" + (votos.size() - si)
                            + " -> " + (r.decisiones().get(p.id) == Consenso.Decision.SIN_DECISION
                                    ? "SIN DECISIÓN" : "decide " + r.decisiones().get(p.id));
                }
                System.out.println(linea);
            }
            System.out.println("Confirmaciones al coordinador: " + decisionesTexto(r.confirmaciones()));
            System.out.println("Decisión final: " + Consenso.textoFinalRonda(r.decisionFinal()));
            if (r.inconsistencias().isEmpty()) {
                System.out.println("Inconsistencias: ninguna");
            } else {
                System.out.println("Inconsistencias:");
                r.inconsistencias().forEach(i -> System.out.println("  - " + i));
            }
            System.out.println("Nodos que se apartaron de la mayoría: " + (r.apartados().isEmpty()
                    ? "ninguno" : r.apartados().stream().map(id -> "P" + id).collect(Collectors.joining(", "))));
            System.out.println("Consenso entre honestos: " + (r.consensoHonestos() ? "SÍ" : "NO"));

            if (r.consensoHonestos()) conConsenso++;
            if (r.decisionFinal() == Consenso.Decision.SIN_DECISION) sinConsenso++;
            if (r.decisionFinal() == Consenso.Decision.SI) aprobadas++;
            if (r.huboInconsistencias()) conInconsistencias++;

            // Fila del CSV (hoja de registro de resultados)
            csv.append(ronda);
            for (Proceso p : nodos) csv.append(",\"").append(votosTexto(r.votosRecibidos().get(p.id), -1)).append('"');
            for (Proceso p : nodos) csv.append(',').append(p.bizantino ? "bizantino"
                    : Consenso.texto(r.decisiones().get(p.id)));
            for (Proceso p : nodos) csv.append(',').append(Consenso.texto(r.confirmaciones().get(p.id)));
            csv.append(',').append(Consenso.textoFinalRonda(r.decisionFinal()))
                    .append(',').append(r.consensoHonestos() ? "SI" : "NO")
                    .append(",\"").append(r.apartados().stream().map(id -> "P" + id).collect(Collectors.joining(" ")))
                    .append("\",\"").append(String.join("; ", r.inconsistencias())).append("\"\n");
        }

        System.out.println();
        System.out.println("=== Resumen de las " + RONDAS_PARTE3 + " rondas ===");
        System.out.println("Rondas con consenso honesto:   " + conConsenso + "/" + RONDAS_PARTE3);
        System.out.println("Rondas APROBADAS:              " + aprobadas + "/" + RONDAS_PARTE3);
        System.out.println("Rondas sin consenso:           " + sinConsenso + "/" + RONDAS_PARTE3);
        System.out.println("Rondas con inconsistencias:    " + conInconsistencias + "/" + RONDAS_PARTE3);
        guardar("parte3_rondas.csv", csv.toString());
    }

    // "P1 Ingesta (bizantino)" o "P3 Búsqueda"
    static String etiquetaRonda(Proceso p) {
        return p.etiqueta() + (p.bizantino ? " (bizantino)" : "");
    }

    // "P2=NO P3=SI P4=SI" (sin el voto propio del nodo 'excluir')
    static String votosTexto(Map<Integer, Voto> votos, int excluir) {
        return votos.entrySet().stream()
                .filter(e -> e.getKey() != excluir)
                .sorted(Map.Entry.comparingByKey())
                .map(e -> "P" + e.getKey() + "=" + e.getValue())
                .collect(Collectors.joining(" "));
    }

    static String decisionesTexto(Map<Integer, Consenso.Decision> decisiones) {
        return decisiones.entrySet().stream()
                .map(e -> "P" + e.getKey() + "=" + Consenso.texto(e.getValue()))
                .collect(Collectors.joining(" "));
    }

    // Nodos de la simulación de la Parte 4: los 5 microservicios y, con N = 7,
    // también el API Gateway y el Frontend de newsproject
    static List<Proceso> crearNodosSimulados(int n) {
        String[] nombres = {"Ingesta", "Clasificación", "Búsqueda", "Usuarios", "Notificaciones",
                "API Gateway", "Frontend"};
        List<Proceso> nodos = new ArrayList<>();
        for (int i = 1; i <= n; i++) {
            nodos.add(new Proceso(i, nombres[i - 1]));
        }
        return nodos;
    }

    // Parte 4: 20 rondas por escenario con 0, 1, 2 (y 3) bizantinos, N = 5 y N = 7
    static void parte4() {
        System.out.println("=== Parte 4: Evaluación de tolerancia a fallos ===");
        System.out.println("(solo simulación, " + RONDAS_PARTE4 + " rondas por escenario; los bizantinos son"
                + " los de ID más bajo y el coordinador, elegido con Bully, es honesto)");
        System.out.println();

        int[][] escenarios = {{5, 0}, {5, 1}, {5, 2}, {7, 0}, {7, 1}, {7, 2}, {7, 3}};
        List<Graficos.Escenario> resultados = new ArrayList<>();
        StringBuilder csv = new StringBuilder("N,f,quorum,bizantinos,cumple_N>=3f+1,rondas,consenso_honesto,"
                + "porcentaje_consenso,aprobadas,sin_consenso,con_inconsistencias\n");

        System.out.println("N | f | Quórum | Bizantinos | N>=3f+1 | Consenso honesto | Aprobadas | Sin consenso | Con inconsistencias");
        for (int[] esc : escenarios) {
            int n = esc[0], biz = esc[1];
            List<Proceso> nodos = crearNodosSimulados(n);
            Proceso coordinador = Bully.eleccion(nodos, nodos.get(0), new Red(false, false), false);
            for (int i = 0; i < biz; i++) {
                nodos.get(i).bizantino = true;
            }

            Consenso consenso = new Consenso(new Random(SEMILLA));
            int conConsenso = 0, aprobadas = 0, sinConsenso = 0, conInconsistencias = 0;
            for (int ronda = 1; ronda <= RONDAS_PARTE4; ronda++) {
                ResultadoRonda r = consenso.ronda(nodos, coordinador, new Red(false, false));
                if (r.consensoHonestos()) conConsenso++;
                if (r.decisionFinal() == Consenso.Decision.SI) aprobadas++;
                if (r.decisionFinal() == Consenso.Decision.SIN_DECISION) sinConsenso++;
                if (r.huboInconsistencias()) conInconsistencias++;
            }

            boolean cumple = n >= 3 * biz + 1;
            int porcentaje = Math.round(100f * conConsenso / RONDAS_PARTE4);
            System.out.printf("%d | %d | %6d | %10d | %-7s | %2d/%d (%3d%%)     | %9d | %12d | %19d%n",
                    n, Consenso.toleranciaF(n), Consenso.quorum(n), biz, cumple ? "Sí" : "No",
                    conConsenso, RONDAS_PARTE4, porcentaje, aprobadas, sinConsenso, conInconsistencias);
            csv.append(n).append(',').append(Consenso.toleranciaF(n)).append(',').append(Consenso.quorum(n))
                    .append(',').append(biz).append(',').append(cumple ? "SI" : "NO")
                    .append(',').append(RONDAS_PARTE4).append(',').append(conConsenso)
                    .append(',').append(porcentaje).append(',').append(aprobadas)
                    .append(',').append(sinConsenso).append(',').append(conInconsistencias).append('\n');
            resultados.add(new Graficos.Escenario(n, biz, RONDAS_PARTE4, conConsenso, sinConsenso, conInconsistencias));
        }

        System.out.println();
        System.out.println("Con N = 5 se tolera f = 1 bizantino y con N = 7, f = 2 (N >= 3f + 1).");
        System.out.println("Dentro de ese límite la mayoría honesta siempre llega al quórum y aprueba;");
        System.out.println("al pasarlo (N=5 con 2, N=7 con 3) aparecen rondas sin consenso.");
        System.out.println();
        guardar("parte4_comparacion.csv", csv.toString());
        try {
            Graficos.generar(resultados, RESULTADOS.resolve("graficos").toFile());
            System.out.println("Gráficos guardados en resultados/graficos/");
        } catch (IOException e) {
            System.out.println("No se pudieron guardar los gráficos: " + e.getMessage());
        }
    }

    // Escribe un archivo dentro de resultados/ (crea la carpeta si no existe)
    static void guardar(String nombre, String contenido) {
        try {
            Files.createDirectories(RESULTADOS);
            Files.writeString(RESULTADOS.resolve(nombre), contenido);
            System.out.println("Registro guardado en resultados/" + nombre);
        } catch (IOException e) {
            System.out.println("No se pudo guardar resultados/" + nombre + ": " + e.getMessage());
        }
    }
}
