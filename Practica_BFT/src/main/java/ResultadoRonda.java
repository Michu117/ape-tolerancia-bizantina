import java.util.List;
import java.util.Map;

// Resultado de una ronda de votación
//   votosRecibidos:   votos que recibió cada nodo (ID receptor -> (ID origen -> voto)), incluido el suyo
//   decisiones:       decisión local de cada nodo honesto al aplicar el quórum
//   confirmaciones:   decisión que cada nodo envió al coordinador (un bizantino puede mentir)
//   decisionFinal:    decisión del sistema; SIN_DECISION significa SIN CONSENSO
//   consensoHonestos: true si todos los honestos decidieron el mismo valor (SI o NO)
//   inconsistencias:  nodos que enviaron votos distintos a distintos destinos y
//                     confirmaciones que no coinciden (vacía si no hubo)
//   apartados:        nodos cuya confirmación se apartó de la mayoría
public record ResultadoRonda(
        Map<Integer, Map<Integer, Voto>> votosRecibidos,
        Map<Integer, Consenso.Decision> decisiones,
        Map<Integer, Consenso.Decision> confirmaciones,
        Consenso.Decision decisionFinal,
        boolean consensoHonestos,
        List<String> inconsistencias,
        List<Integer> apartados) {

    // true si en la ronda se detectó algún comportamiento inconsistente
    public boolean huboInconsistencias() {
        return !inconsistencias.isEmpty();
    }
}
