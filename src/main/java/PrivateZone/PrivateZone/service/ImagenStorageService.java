package PrivateZone.PrivateZone.service;

import org.springframework.web.multipart.MultipartFile;

public interface ImagenStorageService {

    // true si están configuradas la URL y la llave del almacenamiento
    boolean estaConfigurado();

    // valida el archivo, lo sube a la carpeta y devuelve su URL pública; lanza ImagenException si no se puede
    String subir(MultipartFile archivo, String carpeta);

    // borra la imagen de esa URL pública; si falla solo se registra un aviso y se sigue
    void eliminar(String urlPublica);
}
