package PrivateZone.PrivateZone.service;

import PrivateZone.PrivateZone.dto.BaristaRecomendacion;
import java.util.List;

public interface RecomendacionService {

    // baristas activos del Café con su producto recomendado (HU-16, HU-17)
    List<BaristaRecomendacion> getEquipoCafe();

    // cambia el producto que recomienda un barista; productoId null quita la recomendación.
    // Lanza CafeException si el barista o el producto no son válidos.
    void guardar(Long colaboradorId, Long productoId);
}
