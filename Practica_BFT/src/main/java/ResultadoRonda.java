import java.util.List;
import java.util.Map;

// Resultado de una ronda de votación
//   votosRecibidos:     votos que recibió cada nodo receptor (ID del nodo -> votos, incluido el suyo)
//   decisiones:         decisión que tomó cada nodo receptor al aplicar el quórum
//   decisionFinal:      decisión del coordinador, que es la que adopta el sistema
//   consensoHonestos:   true si todos los nodos honestos que decidieron llegaron a lo mismo
//   inconsistencias:    descripción de los desacuerdos detectados (vacía si no hubo)
public record ResultadoRonda(
        Map<Integer, List<Voto>> votosRecibidos,
        Map<Integer, Consenso.Decision> decisiones,
        Consenso.Decision decisionFinal,
        boolean consensoHonestos,
        List<String> inconsistencias) {
}
