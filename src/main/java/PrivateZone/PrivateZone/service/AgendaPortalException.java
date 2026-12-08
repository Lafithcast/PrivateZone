package PrivateZone.PrivateZone.service;

// error de negocio de la Agenda de citas del portal; la clave es un mensaje de messages.properties
public class AgendaPortalException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final String clave;

    public AgendaPortalException(String clave) {
        super(clave);
        this.clave = clave;
    }

    public String getClave() {
        return clave;
    }
}
