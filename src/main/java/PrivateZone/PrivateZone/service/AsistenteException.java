package PrivateZone.PrivateZone.service;

// error de negocio del asistente; la clave es un mensaje de messages.properties y el estado HTTP es el que se responde al navegador
public class AsistenteException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final String clave;
    private final int estadoHttp;

    public AsistenteException(String clave, int estadoHttp) {
        super(clave);
        this.clave = clave;
        this.estadoHttp = estadoHttp;
    }

    public String getClave() {
        return clave;
    }

    public int getEstadoHttp() {
        return estadoHttp;
    }
}
