package PrivateZone.PrivateZone.service.impl;

import PrivateZone.PrivateZone.service.ImagenException;
import PrivateZone.PrivateZone.service.ImagenStorageService;
import java.io.IOException;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.multipart.MultipartFile;

@Service
public class SupabaseImagenStorageService implements ImagenStorageService {

    private static final Logger LOG = LoggerFactory.getLogger(SupabaseImagenStorageService.class);

    static final long TAMANO_MAXIMO = 5L * 1024 * 1024;

    // tipos permitidos y la extensión que se usa para cada uno
    private static final Map<String, String> EXTENSIONES = Map.of(
            "image/jpeg", "jpg",
            "image/png", "png",
            "image/webp", "webp");

    private final RestClient restClient;
    private final String url;
    private final String bucket;
    private final String llave;

    @Autowired
    public SupabaseImagenStorageService(@Value("${supabase.url:}") String url,
            @Value("${supabase.bucket:privatezone}") String bucket,
            @Value("${supabase.secret-key:}") String llave) {
        this(RestClient.builder(), url, bucket, llave);
    }

    // para las pruebas: permite enlazar un servidor simulado al constructor del cliente
    SupabaseImagenStorageService(RestClient.Builder constructor, String url, String bucket, String llave) {
        this.restClient = constructor.build();
        this.url = url == null ? "" : url.trim().replaceAll("/+$", "");
        this.bucket = bucket == null ? "" : bucket.trim();
        this.llave = llave == null ? "" : llave.trim();
    }

    @Override
    public boolean estaConfigurado() {
        return !url.isEmpty() && !bucket.isEmpty() && !llave.isEmpty();
    }

    @Override
    public String subir(MultipartFile archivo, String carpeta) {
        if (!estaConfigurado()) {
            throw new ImagenException("imagen.error.noConfigurado");
        }
        String tipo = validar(archivo);
        // el nombre lo genera el servidor; nunca se usa el que manda la persona
        String ruta = carpeta + "/" + UUID.randomUUID() + "." + EXTENSIONES.get(tipo);
        byte[] contenido;
        try {
            contenido = archivo.getBytes();
        } catch (IOException e) {
            throw new ImagenException("imagen.error.lectura");
        }
        try {
            restClient.post()
                    .uri(url + "/storage/v1/object/" + bucket + "/" + ruta)
                    .headers(this::agregarCredenciales)
                    .contentType(MediaType.parseMediaType(tipo))
                    .body(contenido)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientResponseException e) {
            // solo el código HTTP: nunca la llave ni el cuerpo de la respuesta
            LOG.warn("Supabase respondió con el código {} al subir una imagen", e.getStatusCode().value());
            throw new ImagenException("imagen.error.subida");
        } catch (RuntimeException e) {
            LOG.warn("No se pudo conectar con Supabase para subir una imagen ({})", e.getClass().getSimpleName());
            throw new ImagenException("imagen.error.subida");
        }
        return prefijoPublico() + ruta;
    }

    @Override
    public void eliminar(String urlPublica) {
        if (urlPublica == null || urlPublica.isBlank() || !estaConfigurado()) {
            return;
        }
        String prefijo = prefijoPublico();
        // solo se borran imágenes de este bucket; cualquier otra URL se ignora
        if (!urlPublica.startsWith(prefijo)) {
            return;
        }
        String ruta = urlPublica.substring(prefijo.length());
        try {
            restClient.delete()
                    .uri(url + "/storage/v1/object/" + bucket + "/" + ruta)
                    .headers(this::agregarCredenciales)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientResponseException e) {
            LOG.warn("Supabase respondió con el código {} al borrar una imagen", e.getStatusCode().value());
        } catch (RuntimeException e) {
            LOG.warn("No se pudo conectar con Supabase para borrar una imagen ({})", e.getClass().getSimpleName());
        }
    }

    // valida que el archivo no esté vacío, pese hasta 5 MB y sea JPG, PNG o WEBP por tipo declarado y por sus primeros bytes
    private String validar(MultipartFile archivo) {
        if (archivo == null || archivo.isEmpty()) {
            throw new ImagenException("imagen.error.vacia");
        }
        if (archivo.getSize() > TAMANO_MAXIMO) {
            throw new ImagenException("imagen.error.tamano");
        }
        String tipo = archivo.getContentType() == null ? "" : archivo.getContentType().toLowerCase();
        if (!EXTENSIONES.containsKey(tipo)) {
            throw new ImagenException("imagen.error.tipo");
        }
        byte[] inicio;
        try {
            inicio = archivo.getInputStream().readNBytes(12);
        } catch (IOException e) {
            throw new ImagenException("imagen.error.lectura");
        }
        if (!coincide(tipo, inicio)) {
            throw new ImagenException("imagen.error.contenido");
        }
        return tipo;
    }

    // firmas de archivo: JPEG FF D8 FF, PNG 89 'PNG' 0D 0A 1A 0A y WEBP 'RIFF' .... 'WEBP'
    private static boolean coincide(String tipo, byte[] b) {
        return switch (tipo) {
            case "image/jpeg" -> b.length >= 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF;
            case "image/png" -> b.length >= 8 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G'
                    && b[4] == 0x0D && b[5] == 0x0A && b[6] == 0x1A && b[7] == 0x0A;
            case "image/webp" -> b.length >= 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                    && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P';
            default -> false;
        };
    }

    private String prefijoPublico() {
        return url + "/storage/v1/object/public/" + bucket + "/";
    }

    // la llave solo viaja en estos encabezados hacia Supabase; las llaves en formato JWT también van como Bearer
    private void agregarCredenciales(HttpHeaders headers) {
        headers.set("apikey", llave);
        if (llave.startsWith("eyJ")) {
            headers.setBearerAuth(llave);
        }
    }
}
