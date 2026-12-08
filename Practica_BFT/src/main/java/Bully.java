import java.util.List;
import java.util.TreeSet;

// Algoritmo Bully: elige como coordinador al proceso activo de mayor ID
public class Bully {

    // Ejecuta la elección que inicia 'iniciador' y devuelve el nuevo coordinador.
    // Si 'narrar' es true, explica en consola cada paso de la elección.
    public static Proceso eleccion(List<Proceso> procesos, Proceso iniciador, Red red, boolean narrar) {
        // Procesos que deben iniciar su propia elección, ordenados por ID ascendente
        TreeSet<Integer> pendientes = new TreeSet<>();
        // Procesos que ya hicieron su elección (cada uno la hace una sola vez)
        TreeSet<Integer> yaIniciaron = new TreeSet<>();
        pendientes.add(iniciador.id);

        Proceso ganador = null;

        while (!pendientes.isEmpty()) {
            Proceso actual = procesos.get(pendientes.pollFirst() - 1); // P1 está en la posición 0
            yaIniciaron.add(actual.id);

            if (narrar) {
                System.out.println();
                System.out.println("P" + actual.id + " inicia una elección: envía ELECTION a los procesos de ID mayor");
            }

            boolean recibioOk = false;
            for (Proceso otro : procesos) {
                if (otro.id <= actual.id) {
                    continue; // solo se pregunta a los de ID mayor
                }
                boolean respondio = actual.enviarMensaje(otro, TipoMensaje.ELECTION, red);
                if (respondio) {
                    // El proceso de ID mayor está vivo: responde OK y toma el control
                    otro.enviarMensaje(actual, TipoMensaje.OK, red);
                    recibioOk = true;
                    if (!yaIniciaron.contains(otro.id)) {
                        pendientes.add(otro.id);
                    }
                }
            }

            if (!recibioOk) {
                // Nadie con ID mayor respondió: este proceso gana la elección
                ganador = actual;
                if (narrar) {
                    System.out.println("P" + actual.id + " no recibió ningún OK: se declara coordinador");
                }
            } else if (narrar) {
                System.out.println("P" + actual.id + " recibió OK: deja la elección a los procesos mayores");
            }
        }

        anunciarCoordinador(procesos, ganador, red, narrar);
        return ganador;
    }

    // El ganador envía COORDINATOR a todos los demás procesos activos
    private static void anunciarCoordinador(List<Proceso> procesos, Proceso ganador, Red red, boolean narrar) {
        if (narrar) {
            System.out.println();
            System.out.println("P" + ganador.id + " anuncia que es el nuevo coordinador:");
        }
        ganador.coordinador = ganador.id;
        for (Proceso otro : procesos) {
            if (otro != ganador && otro.activo) {
                ganador.enviarMensaje(otro, TipoMensaje.COORDINATOR, red);
                otro.coordinador = ganador.id; // cada proceso actualiza su coordinador
            }
        }
    }
}
