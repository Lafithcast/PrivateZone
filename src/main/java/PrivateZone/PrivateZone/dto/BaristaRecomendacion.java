package PrivateZone.PrivateZone.dto;

import PrivateZone.PrivateZone.domain.Colaborador;
import PrivateZone.PrivateZone.domain.Producto;

// un barista del Café con el producto que recomienda (null si todavía no eligió uno)
public record BaristaRecomendacion(Colaborador barista, Producto producto) {

    // en la página pública solo se muestra una recomendación que hoy se puede pedir
    public boolean isVisible() {
        return producto != null && producto.isDisponible();
    }
}
