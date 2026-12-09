package PrivateZone.PrivateZone.dto;

import lombok.Data;

// formulario "Agregar servicio" del portal; los especialistas se asignan según el puesto
@Data
public class ServicioForm {

    private String nombre;
    private String descripcion;
    private Long categoriaId;
    private Integer duracionMinutos;
    private Integer precio;
}
