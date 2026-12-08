package PrivateZone.PrivateZone.dto;

import PrivateZone.PrivateZone.domain.Resena;
import java.util.ArrayList;
import java.util.List;
import lombok.Data;

// datos de la pantalla "Reseñas" del portal, ya calculados para mostrarse
@Data
public class ResenasModeracion {

    // filtro aplicado: PENDIENTE, APROBADA, RECHAZADA o TODAS
    private String filtro;

    // conteos de todas las reseñas, sin tener en cuenta el filtro
    private long pendientes;
    private long aprobadas;
    private long rechazadas;
    private long total;

    private List<Fila> resenas = new ArrayList<>();

    // una fila de la tabla con los estados a los que se puede pasar
    @Data
    public static class Fila {

        private Resena resena;
        private String estadoClase;
        private List<String> acciones = new ArrayList<>();
    }
}
