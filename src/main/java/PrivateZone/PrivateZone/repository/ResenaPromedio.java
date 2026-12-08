package PrivateZone.PrivateZone.repository;

// promedio y cantidad de reseñas aprobadas de un servicio, calculados en la base de datos
public interface ResenaPromedio {

    Long getServicioId();

    Double getPromedio();

    Long getCantidad();
}
