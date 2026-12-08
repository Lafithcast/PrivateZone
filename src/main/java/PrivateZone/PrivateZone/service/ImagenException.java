package PrivateZone.PrivateZone.service;

// error al validar o guardar una imagen; el mensaje nunca incluye datos de la conexión con Supabase
public class ImagenException extends ContenidoException {

    private static final long serialVersionUID = 1L;

    public ImagenException(String clave) {
        super(clave);
    }
}
