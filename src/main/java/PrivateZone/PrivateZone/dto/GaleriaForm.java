package PrivateZone.PrivateZone.dto;

import lombok.Data;

// datos del formulario de imagen de la galería del portal
@Data
public class GaleriaForm {

    private String titulo;
    private String descripcion;
    private Long categoriaId;
    private boolean activa = true;
    private Integer orden = 0;

    // solo para mostrar la imagen actual al editar; no se lee del formulario
    private String imagenUrl;
}
