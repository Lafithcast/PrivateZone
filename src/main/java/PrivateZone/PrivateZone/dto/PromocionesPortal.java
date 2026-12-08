package PrivateZone.PrivateZone.dto;

import PrivateZone.PrivateZone.domain.Promocion;
import java.util.ArrayList;
import java.util.List;
import lombok.Data;

// datos de la pantalla "Promociones" del portal, ya calculados para mostrarse
@Data
public class PromocionesPortal {

    // filtro aplicado: VIGENTE, PROGRAMADA, VENCIDA, INACTIVA o TODAS
    private String filtro;

    // conteos de todas las promociones, sin tener en cuenta el filtro
    private int total;
    private int vigentes;
    private int programadas;
    private int vencidas;
    private int inactivas;

    private List<Fila> promociones = new ArrayList<>();

    // una fila de la tabla con su estado calculado
    @Data
    public static class Fila {

        private Promocion promocion;
        private String estado;
        private String estadoClase;
    }
}
