package PrivateZone.PrivateZone.service;

// error de negocio al agendar una cita; la clave es un mensaje de messages.properties
public class AgendaException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final String clave;

    public AgendaException(String clave) {
        super(clave);
        this.clave = clave;
    }

    public String getClave() {
        return clave;
    }
}
