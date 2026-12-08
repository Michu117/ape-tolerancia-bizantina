import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// Consulta el estado de los microservicios de newsproject (GET /api/status del gateway)
// y crea los procesos P1..P5 a partir de esa respuesta. No modifica newsproject.
public class EstadoNewsproject {

    // Clave en el JSON de /api/status -> nombre del nodo. El orden define el ID (P1..P5).
    public static final Map<String, String> MICROSERVICIOS = new LinkedHashMap<>();
    static {
        MICROSERVICIOS.put("ingesta", "Ingesta");
        MICROSERVICIOS.put("clasificacion", "Clasificación");
        MICROSERVICIOS.put("busqueda", "Búsqueda");
        MICROSERVICIOS.put("usuarios", "Usuarios");
        MICROSERVICIOS.put("notificaciones", "Notificaciones");
    }

    // URL del gateway: dentro de Docker llega por la variable GATEWAY_URL
    public static String urlGateway() {
        String url = System.getenv("GATEWAY_URL");
        return (url == null || url.isBlank()) ? "http://localhost:8080" : url;
    }

    // Devuelve, para cada microservicio, "ok" o "down".
    // Lanza IOException si el gateway no responde.
    public static Map<String, String> consultar() throws IOException {
        HttpClient cliente = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .build();
        HttpRequest peticion = HttpRequest.newBuilder(URI.create(urlGateway() + "/api/status"))
                .timeout(Duration.ofSeconds(10))
                .GET()
                .build();

        String json;
        try {
            HttpResponse<String> respuesta = cliente.send(peticion, HttpResponse.BodyHandlers.ofString());
            if (respuesta.statusCode() != 200) {
                throw new IOException("el gateway respondió HTTP " + respuesta.statusCode());
            }
            json = respuesta.body();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("consulta interrumpida");
        }

        // Lectura simple del JSON con expresiones regulares. Cada servicio aparece así:
        //   "ingesta": {"status": "ok", "http_status": 200, ...}
        Map<String, String> estados = new LinkedHashMap<>();
        for (String clave : MICROSERVICIOS.keySet()) {
            Pattern patron = Pattern.compile("\"" + clave + "\"\\s*:\\s*\\{\\s*\"status\"\\s*:\\s*\"(\\w+)\"");
            Matcher m = patron.matcher(json);
            estados.put(clave, m.find() ? m.group(1) : "down"); // si no aparece, se toma como caído
        }
        return estados;
    }

    // Crea P1..P5 con el nombre del microservicio; un nodo está activo si su estado es "ok"
    public static List<Proceso> crearProcesos(Map<String, String> estados) {
        List<Proceso> procesos = new ArrayList<>();
        int id = 1;
        for (Map.Entry<String, String> e : MICROSERVICIOS.entrySet()) {
            Proceso p = new Proceso(id++, e.getValue());
            p.activo = "ok".equals(estados.get(e.getKey()));
            procesos.add(p);
        }
        return procesos;
    }
}
