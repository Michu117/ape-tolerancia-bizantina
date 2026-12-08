import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Lógica de votación con la regla de quórum de los sistemas BFT
public class Consenso {

    // Decisión que toma un nodo después de contar los votos
    public enum Decision { SI, NO, SIN_DECISION }

    // f: máximo de nodos bizantinos que se toleran con n nodos (división entera)
    public static int toleranciaF(int n) {
        return (n - 1) / 3;
    }

    // q: votos iguales que hacen falta para decidir
    public static int quorum(int n) {
        return n - toleranciaF(n);
    }

    // Aplica el quórum a los votos recibidos por un nodo (incluido el suyo)
    public static Decision decidir(List<Voto> votos, int n) {
        int q = quorum(n);
        long si = votos.stream().filter(v -> v == Voto.SI).count();
        long no = votos.size() - si;
        if (si >= q) return Decision.SI;
        if (no >= q) return Decision.NO;
        return Decision.SIN_DECISION;
    }

    // Voto que 'origen' envía a 'destino'. La transacción es válida, así que
    // un nodo honesto vota SI. (El comportamiento bizantino se agrega en el avance 2).
    public static Voto votoDe(Proceso origen, Proceso destino) {
        return Voto.SI;
    }

    // Ronda de votación: cada nodo activo envía su voto a cada receptor por la red.
    // Cada receptor suma su propio voto y aplica el quórum. La decisión final es
    // la del coordinador. En la Parte 2 el único receptor es el coordinador.
    public static ResultadoRonda votar(List<Proceso> nodos, List<Proceso> receptores,
                                       Proceso coordinador, Red red) {
        int n = nodos.size();
        Map<Integer, List<Voto>> votosRecibidos = new LinkedHashMap<>();
        Map<Integer, Decision> decisiones = new LinkedHashMap<>();

        for (Proceso receptor : receptores) {
            List<Voto> votos = new ArrayList<>();
            for (Proceso origen : nodos) {
                if (origen == receptor || !origen.activo) {
                    continue; // el voto propio no viaja por la red; un nodo caído no vota
                }
                Voto voto = votoDe(origen, receptor);
                if (red.enviarVoto(origen, receptor, voto)) {
                    votos.add(voto);
                }
            }
            // El receptor también vota
            Voto propio = votoDe(receptor, receptor);
            votos.add(propio);
            System.out.println("     P" + receptor.id + " (voto propio) : " + propio);

            votosRecibidos.put(receptor.id, votos);
            decisiones.put(receptor.id, decidir(votos, n));
        }

        // Los honestos deben coincidir; si no, se registra la inconsistencia
        List<String> inconsistencias = new ArrayList<>();
        Decision referencia = null;
        for (Proceso r : receptores) {
            Decision d = decisiones.get(r.id);
            if (r.bizantino || d == Decision.SIN_DECISION) {
                continue;
            }
            if (referencia == null) {
                referencia = d;
            } else if (d != referencia) {
                inconsistencias.add("P" + r.id + " decidió " + d + " y otro honesto decidió " + referencia);
            }
        }

        return new ResultadoRonda(votosRecibidos, decisiones, decisiones.get(coordinador.id),
                inconsistencias.isEmpty(), inconsistencias);
    }

    // Texto de la decisión final para mostrar en consola
    public static String textoFinal(Decision d) {
        return switch (d) {
            case SI -> "APROBADA";
            case NO -> "RECHAZADA";
            case SIN_DECISION -> "SIN DECISIÓN (no se alcanzó el quórum)";
        };
    }
}
