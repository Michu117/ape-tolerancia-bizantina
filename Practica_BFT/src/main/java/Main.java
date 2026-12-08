import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class Main {

    // Carpeta donde el programa deja sus resultados (montada como volumen en Docker)
    static final Path RESULTADOS = Path.of("resultados");

    public static void main(String[] args) {
        String modo = args.length > 0 ? args[0] : "todo";

        switch (modo) {
            case "parte1" -> parte1();
            case "parte2", "parte3", "parte4", "todo" -> System.out.println("Pendiente");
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
