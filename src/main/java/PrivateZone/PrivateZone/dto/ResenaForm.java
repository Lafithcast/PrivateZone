package PrivateZone.PrivateZone.dto;

import java.io.Serializable;
import lombok.Data;

// datos del formulario público para dejar una reseña
@Data
public class ResenaForm implements Serializable {

    private static final long serialVersionUID = 1L;

    private String nombre;

    private Integer calificacion;

    private String comentario;

    // campo señuelo oculto: las personas lo dejan vacío y los bots suelen llenarlo
    private String web;
}
