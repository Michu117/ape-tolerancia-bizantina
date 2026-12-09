import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

// Simula la red por la que viajan los mensajes y lleva el registro de todos ellos
public class Red {

    // Tiempo que tarda un mensaje en llegar a un proceso activo
    public static final int LATENCIA_MS = 20;
    // Tiempo que se espera una respuesta antes de dar por caído al destino
    public static final int TIMEOUT_MS = 100;

    private final List<String> registro = new ArrayList<>();
    private final Map<TipoMensaje, Integer> contadores = new EnumMap<>(TipoMensaje.class);
    private final boolean mostrarMensajes; // si es false, no imprime cada mensaje
    private final boolean conDemora;       // si es false, no espera la latencia (simulación rápida)

    public Red(boolean mostrarMensajes) {
        this(mostrarMensajes, true);
    }

    public Red(boolean mostrarMensajes, boolean conDemora) {
        this.mostrarMensajes = mostrarMensajes;
        this.conDemora = conDemora;
        for (TipoMensaje tipo : TipoMensaje.values()) {
            contadores.put(tipo, 0);
        }
    }

    // Envía un mensaje, lo registra y simula la demora de la red.
    // Devuelve true si el destino está activo.
    public boolean enviar(Proceso origen, Proceso destino, TipoMensaje tipo) {
        contadores.put(tipo, contadores.get(tipo) + 1);

        String linea = String.format("[%02d] %-12s P%d -> P%d",
                registro.size() + 1, tipo, origen.id, destino.id);

        boolean recibido = destino.activo;
        if (recibido) {
            esperar(LATENCIA_MS);              // el mensaje viaja por la red
            if (tipo == TipoMensaje.PING) {
                linea += "   (respondió)";
            }
        } else {
            esperar(TIMEOUT_MS);               // nadie responde: se agota la espera
            linea += "   (sin respuesta: P" + destino.id + " inactivo)";
        }

        registro.add(linea);
        if (mostrarMensajes) {
            System.out.println(linea);
        }
        return recibido;
    }

    // Envía un voto del consenso, lo registra y simula la demora de la red.
    // Devuelve true si el destino está activo y recibió el voto.
    public boolean enviarVoto(Proceso origen, Proceso destino, Voto voto) {
        contadores.put(TipoMensaje.VOTO, contadores.get(TipoMensaje.VOTO) + 1);

        String linea = String.format("[%02d] VOTO  P%d -> P%d : %s",
                registro.size() + 1, origen.id, destino.id, voto);

        boolean recibido = destino.activo;
        if (recibido) {
            esperar(LATENCIA_MS);
        } else {
            esperar(TIMEOUT_MS);
            linea += "   (sin respuesta: P" + destino.id + " inactivo)";
        }

        registro.add(linea);
        if (mostrarMensajes) {
            System.out.println(linea);
        }
        return recibido;
    }

    // Envía al coordinador la decisión local de un nodo (fase de confirmación)
    public boolean enviarConfirmacion(Proceso origen, Proceso destino, String decision) {
        contadores.put(TipoMensaje.CONFIRMACION, contadores.get(TipoMensaje.CONFIRMACION) + 1);
        String linea = String.format("[%02d] CONFIRMACION  P%d -> P%d : %s",
                registro.size() + 1, origen.id, destino.id, decision);
        boolean recibido = destino.activo;
        esperar(recibido ? LATENCIA_MS : TIMEOUT_MS);
        registro.add(linea);
        if (mostrarMensajes) {
            System.out.println(linea);
        }
        return recibido;
    }

    // Cantidad de mensajes enviados de un tipo
    public int contar(TipoMensaje tipo) {
        return contadores.get(tipo);
    }

    // Total de mensajes de la elección (el PING de detección no se cuenta)
    public int totalEleccion() {
        return contar(TipoMensaje.ELECTION) + contar(TipoMensaje.OK) + contar(TipoMensaje.COORDINATOR);
    }

    // Muestra cuántos mensajes de la elección se enviaron, por tipo y en total
    public void mostrarResumen() {
        System.out.println("Mensajes ELECTION:     " + contar(TipoMensaje.ELECTION));
        System.out.println("Mensajes OK:           " + contar(TipoMensaje.OK));
        System.out.println("Mensajes COORDINATOR:  " + contar(TipoMensaje.COORDINATOR));
        System.out.println("Total de mensajes:     " + totalEleccion());
    }

    private void esperar(int milisegundos) {
        if (!conDemora) {
            return;
        }
        try {
            Thread.sleep(milisegundos);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
