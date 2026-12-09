package PrivateZone.PrivateZone.service;

import java.util.List;

// errores de negocio del Café (reservas, pedidos, menú); cada clave es un mensaje de messages.properties
public class CafeException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final List<String> claves;

    public CafeException(String clave) {
        this(List.of(clave));
    }

    public CafeException(List<String> claves) {
        super(String.join(", ", claves));
        this.claves = List.copyOf(claves);
    }

    public List<String> getClaves() {
        return claves;
    }
}
