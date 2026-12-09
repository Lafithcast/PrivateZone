package PrivateZone.PrivateZone.dto;

import java.time.LocalDate;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

// datos del formulario de promoción del portal
@Data
public class PromocionForm {

    private String etiqueta;
    private String titulo;
    private String descripcion;
    private Integer precio;
    private Integer precioAnterior;
    private String icono = "bi-stars";
    private String area = "SALON";
    private boolean activa = true;
    private Integer orden = 0;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate fechaInicio;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate fechaFin;

    // solo para mostrar la imagen actual al editar; no se lee del formulario
    private String imagenUrl;
}
