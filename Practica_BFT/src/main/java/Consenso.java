import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

// Lógica de votación con la regla de quórum de los sistemas BFT
public class Consenso {

    // Decisión que toma un nodo después de contar los votos
    public enum Decision { SI, NO, SIN_DECISION }

    // Generador al azar de los nodos bizantinos (semilla fija: resultados repetibles)
    private final Random random;

    public Consenso(Random random) {
        this.random = random;
    }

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

    // ---- Comportamiento de cada nodo ----

    // Voto que 'origen' envía a 'destino'. La transacción es válida, así que un
    // nodo honesto vota SI a todos. Un nodo bizantino elige SI o NO al azar para
    // cada destino: a unos les dice SI y a otros NO.
    public Voto votoDe(Proceso origen, Proceso destino) {
        if (origen.bizantino) {
            return random.nextBoolean() ? Voto.SI : Voto.NO;
        }
        return Voto.SI;
    }

    // Decisión que un nodo confirma al coordinador. El honesto envía la que
    // calculó con el quórum; el bizantino envía SI o NO al azar.
    public Decision confirmacionDe(Proceso nodo, Decision decisionLocal) {
        if (nodo.bizantino) {
            return random.nextBoolean() ? Decision.SI : Decision.NO;
        }
        return decisionLocal;
    }

    // ---- Parte 2: votación simple recopilada por el coordinador ----

    // Cada nodo activo envía su voto a cada receptor por la red. Cada receptor
    // suma su propio voto y aplica el quórum. La decisión final es la del
    // coordinador. En la Parte 2 el único receptor es el coordinador.
    public ResultadoRonda votar(List<Proceso> nodos, List<Proceso> receptores,
                                Proceso coordinador, Red red) {
        int n = nodos.size();
        Map<Integer, Map<Integer, Voto>> votosRecibidos = new LinkedHashMap<>();
        Map<Integer, Decision> decisiones = new LinkedHashMap<>();

        for (Proceso receptor : receptores) {
            Map<Integer, Voto> votos = new LinkedHashMap<>();
            for (Proceso origen : nodos) {
                if (origen == receptor || !origen.activo) {
                    continue; // el voto propio no viaja por la red; un nodo caído no vota
                }
                Voto voto = votoDe(origen, receptor);
                if (red.enviarVoto(origen, receptor, voto)) {
                    votos.put(origen.id, voto);
                }
            }
            // El receptor también vota
            Voto propio = votoDe(receptor, receptor);
            votos.put(receptor.id, propio);
            System.out.println("     P" + receptor.id + " (voto propio) : " + propio);

            votosRecibidos.put(receptor.id, votos);
            decisiones.put(receptor.id, decidir(new ArrayList<>(votos.values()), n));
        }

        boolean consenso = decisiones.values().stream().distinct().count() == 1
                && !decisiones.containsValue(Decision.SIN_DECISION);
        return new ResultadoRonda(votosRecibidos, decisiones, Map.of(), decisiones.get(coordinador.id),
                consenso, List.of(), List.of());
    }

    // ---- Partes 3 y 4: ronda completa con nodos bizantinos ----

    // 1. Votación: cada nodo envía su voto a todos los demás.
    // 2. Decisión local: cada honesto aplica el quórum con lo recibido más su voto.
    // 3. Confirmación: cada nodo envía su decisión al coordinador.
    // 4. Coordinador: decide con q confirmaciones iguales y detecta inconsistencias.
    // 5. Observador: revisa si los honestos coincidieron y quién mintió.
    public ResultadoRonda ronda(List<Proceso> nodos, Proceso coordinador, Red red) {
        int n = nodos.size();
        int q = quorum(n);

        // 1. Votación (se guarda también lo que envió cada nodo a cada destino)
        Map<Integer, Map<Integer, Voto>> votosRecibidos = new LinkedHashMap<>();
        Map<Integer, Map<Integer, Voto>> votosEnviados = new LinkedHashMap<>();
        for (Proceso p : nodos) {
            votosRecibidos.put(p.id, new LinkedHashMap<>());
            votosEnviados.put(p.id, new LinkedHashMap<>());
        }
        for (Proceso origen : nodos) {
            for (Proceso destino : nodos) {
                if (origen == destino) {
                    continue;
                }
                Voto voto = votoDe(origen, destino);
                votosEnviados.get(origen.id).put(destino.id, voto);
                if (red.enviarVoto(origen, destino, voto)) {
                    votosRecibidos.get(destino.id).put(origen.id, voto);
                }
            }
        }

        // 2. Decisión local de los honestos (con su propio voto)
        Map<Integer, Decision> decisiones = new LinkedHashMap<>();
        for (Proceso p : nodos) {
            if (p.bizantino) {
                continue;
            }
            Voto propio = votoDe(p, p);
            votosRecibidos.get(p.id).put(p.id, propio);
            decisiones.put(p.id, decidir(new ArrayList<>(votosRecibidos.get(p.id).values()), n));
        }

        // 3. Confirmación al coordinador
        Map<Integer, Decision> confirmaciones = new LinkedHashMap<>();
        for (Proceso p : nodos) {
            Decision d = confirmacionDe(p, decisiones.get(p.id));
            confirmaciones.put(p.id, d);
            if (p != coordinador) {
                red.enviarConfirmacion(p, coordinador, texto(d));
            }
        }

        // 4. Coordinador: decisión final con q confirmaciones iguales
        long si = confirmaciones.values().stream().filter(d -> d == Decision.SI).count();
        long no = confirmaciones.values().stream().filter(d -> d == Decision.NO).count();
        Decision decisionFinal = si >= q ? Decision.SI : (no >= q ? Decision.NO : Decision.SIN_DECISION);

        // El coordinador detecta qué nodos se apartaron de la mayoría
        Decision mayoria = mayoria(confirmaciones);
        List<Integer> apartados = new ArrayList<>();
        for (Map.Entry<Integer, Decision> e : confirmaciones.entrySet()) {
            if (e.getValue() != mayoria) {
                apartados.add(e.getKey());
            }
        }

        // 5. Observador: nodos que enviaron votos distintos a distintos destinos
        List<String> inconsistencias = new ArrayList<>();
        for (Map.Entry<Integer, Map<Integer, Voto>> e : votosEnviados.entrySet()) {
            List<Integer> aSi = new ArrayList<>();
            List<Integer> aNo = new ArrayList<>();
            e.getValue().forEach((destino, voto) -> (voto == Voto.SI ? aSi : aNo).add(destino));
            if (!aSi.isEmpty() && !aNo.isEmpty()) {
                inconsistencias.add("P" + e.getKey() + " envió SI a " + listar(aSi) + " y NO a " + listar(aNo));
            }
        }
        if (!apartados.isEmpty()) {
            inconsistencias.add("confirmaciones distintas al coordinador");
        }

        // Consenso honesto: todos los honestos decidieron el mismo valor (SI o NO)
        boolean consensoHonestos = decisiones.values().stream().distinct().count() == 1
                && !decisiones.containsValue(Decision.SIN_DECISION);

        return new ResultadoRonda(votosRecibidos, decisiones, confirmaciones, decisionFinal,
                consensoHonestos, inconsistencias, apartados);
    }

    // Valor más repetido entre las confirmaciones
    private static Decision mayoria(Map<Integer, Decision> confirmaciones) {
        Decision mejor = null;
        long max = -1;
        for (Decision d : Decision.values()) {
            long c = confirmaciones.values().stream().filter(x -> x == d).count();
            if (c > max) {
                max = c;
                mejor = d;
            }
        }
        return mejor;
    }

    // "P3", "P3, P5", "P2, P3, P5"
    public static String listar(List<Integer> ids) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < ids.size(); i++) {
            if (i > 0) {
                sb.append(", ");
            }
            sb.append("P").append(ids.get(i));
        }
        return sb.toString();
    }

    // Texto de una decisión local
    public static String texto(Decision d) {
        return d == Decision.SIN_DECISION ? "SIN DECISIÓN" : d.name();
    }

    // Texto de la decisión final del sistema (Parte 2)
    public static String textoFinal(Decision d) {
        return switch (d) {
            case SI -> "APROBADA";
            case NO -> "RECHAZADA";
            case SIN_DECISION -> "SIN DECISIÓN (no se alcanzó el quórum)";
        };
    }

    // Texto de la decisión final tras las confirmaciones (Partes 3 y 4)
    public static String textoFinalRonda(Decision d) {
        return d == Decision.SIN_DECISION ? "SIN CONSENSO" : textoFinal(d);
    }
}
