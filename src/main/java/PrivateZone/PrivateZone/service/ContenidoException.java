package PrivateZone.PrivateZone.service;

import java.util.List;

// errores de negocio al gestionar promociones y galería; cada clave es un mensaje de messages.properties
public class ContenidoException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final List<String> claves;

    public ContenidoException(String clave) {
        this(List.of(clave));
    }

    public ContenidoException(List<String> claves) {
        super(String.join(", ", claves));
        this.claves = claves;
    }

    public List<String> getClaves() {
        return claves;
    }
}
