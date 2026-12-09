package PrivateZone.PrivateZone.dto;

import lombok.Data;

// formulario "Agregar producto" del portal (la imagen llega aparte como archivo)
@Data
public class ProductoForm {

    private String nombre;
    private String descripcion;
    private Long categoriaId;
    private Integer precio;
    private boolean paraLlevar = true;
    private boolean disponible = true;
}
