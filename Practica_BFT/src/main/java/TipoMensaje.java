// Tipos de mensaje que pueden intercambiar los procesos
public enum TipoMensaje {
    ELECTION,     // "Quiero iniciar una elección": se envía a los procesos de ID mayor
    OK,           // "Estoy vivo y tengo ID mayor": respuesta a un ELECTION
    COORDINATOR,  // "Yo soy el nuevo coordinador": lo envía el ganador a todos
    PING,         // Solo para comprobar si el coordinador sigue respondiendo
    VOTO,         // Voto (SI o NO) que un nodo envía en el consenso
    CONFIRMACION  // Decisión local que cada nodo envía al coordinador
}
