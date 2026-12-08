package PrivateZone.PrivateZone.service;

import PrivateZone.PrivateZone.dto.HistorialAsistente;

public interface AsistenteIaService {

    // true si el asistente tiene la llave del modelo configurada
    boolean estaDisponible();

    // responde un mensaje con el modelo y sus herramientas, y guarda el turno en el historial; lanza AsistenteException si no se puede
    String conversar(HistorialAsistente historial, String mensaje);
}
