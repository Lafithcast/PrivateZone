package PrivateZone.PrivateZone.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

// promedio (1 a 5) y cantidad de reseñas aprobadas de un servicio
@Data
@AllArgsConstructor
public class ResenaResumen {

    private double promedio;
    private long cantidad;
}
