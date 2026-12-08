package PrivateZone.PrivateZone.service;

import java.util.List;

// errores de negocio de las reseñas; cada clave es un mensaje de messages.properties
public class ResenaException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final List<String> claves;

    public ResenaException(String clave) {
        this(List.of(clave));
    }

    public ResenaException(List<String> claves) {
        super(String.join(", ", claves));
        this.claves = claves;
    }

    public List<String> getClaves() {
        return claves;
    }
}
