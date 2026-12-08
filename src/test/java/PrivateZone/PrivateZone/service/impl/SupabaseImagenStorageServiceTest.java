package PrivateZone.PrivateZone.service.impl;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import PrivateZone.PrivateZone.service.ImagenException;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.client.ExpectedCount;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class SupabaseImagenStorageServiceTest {

    private static final String URL = "https://ejemplo.supabase.co";
    private static final String LLAVE = "sb_secret_ejemplo_no_real";
    private static final String PUBLICO = URL + "/storage/v1/object/public/privatezone/";

    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 16, 'J', 'F', 'I', 'F', 0, 1};
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 13};
    private static final byte[] WEBP = {'R', 'I', 'F', 'F', 1, 2, 3, 4, 'W', 'E', 'B', 'P'};

    private MockRestServiceServer servidor;
    private SupabaseImagenStorageService storage;

    @BeforeEach
    void preparar() {
        RestClient.Builder constructor = RestClient.builder();
        servidor = MockRestServiceServer.bindTo(constructor).build();
        storage = new SupabaseImagenStorageService(constructor, URL, "privatezone", LLAVE);
    }

    private MockMultipartFile archivo(String nombre, String tipo, byte[] contenido) {
        return new MockMultipartFile("imagen", nombre, tipo, contenido);
    }

    private String claveDelError(MockMultipartFile f) {
        return assertThrows(ImagenException.class, () -> storage.subir(f, "galeria")).getClaves().get(0);
    }

    @Test
    void archivoVacioSeRechaza() {
        assertEquals("imagen.error.vacia", claveDelError(archivo("a.jpg", "image/jpeg", new byte[0])));
        assertEquals("imagen.error.vacia",
                assertThrows(ImagenException.class, () -> storage.subir(null, "galeria")).getClaves().get(0));
        servidor.verify();
    }

    @Test
    void tipoNoPermitidoSeRechaza() {
        assertEquals("imagen.error.tipo", claveDelError(archivo("a.gif", "image/gif", JPEG)));
        assertEquals("imagen.error.tipo", claveDelError(archivo("a.pdf", "application/pdf", JPEG)));
        assertEquals("imagen.error.tipo", claveDelError(archivo("a.jpg", null, JPEG)));
    }

    @Test
    void masDeCincoMegasSeRechaza() {
        byte[] grande = new byte[5 * 1024 * 1024 + 1];
        System.arraycopy(JPEG, 0, grande, 0, JPEG.length);
        assertEquals("imagen.error.tamano", claveDelError(archivo("a.jpg", "image/jpeg", grande)));
    }

    @Test
    void bytesQueNoCoincidenConElTipoSeRechazan() {
        // un PNG que dice ser JPEG, texto que dice ser PNG, un JPEG que dice ser WEBP y un archivo casi vacío
        assertEquals("imagen.error.contenido", claveDelError(archivo("a.jpg", "image/jpeg", PNG)));
        assertEquals("imagen.error.contenido", claveDelError(archivo("a.png", "image/png", "<script>alert(1)</script>".getBytes())));
        assertEquals("imagen.error.contenido", claveDelError(archivo("a.webp", "image/webp", JPEG)));
        assertEquals("imagen.error.contenido", claveDelError(archivo("a.jpg", "image/jpeg", new byte[] {1, 2})));
    }

    @Test
    void nombreGeneradoConUuidYExtensionDelTipo() {
        AtomicReference<String> uri = new AtomicReference<>();
        servidor.expect(ExpectedCount.times(3), request -> uri.set(request.getURI().toString()))
                .andRespond(withSuccess());

        String jpg = storage.subir(archivo("../../mi foto.PHP", "image/jpeg", JPEG), "galeria");
        String png = storage.subir(archivo("x.jpg", "image/png", PNG), "promociones");
        String webp = storage.subir(archivo("y", "image/webp", WEBP), "galeria");

        String uuid = "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}";
        String base = PUBLICO.replace(".", "\\.");
        assertTrue(jpg.matches(base + "galeria/" + uuid + "\\.jpg"), jpg);
        assertTrue(png.matches(base + "promociones/" + uuid + "\\.png"), png);
        assertTrue(webp.matches(base + "galeria/" + uuid + "\\.webp"), webp);
        // el nombre que mandó la persona no aparece por ningún lado
        assertFalse(jpg.contains("foto") || jpg.contains("PHP"));
        assertTrue(uri.get().startsWith(URL + "/storage/v1/object/privatezone/galeria/"));
        servidor.verify();
    }

    @Test
    void laLlaveViajaSoloEnLosEncabezados() {
        AtomicReference<HttpHeaders> encabezados = new AtomicReference<>();
        AtomicReference<String> uri = new AtomicReference<>();
        servidor.expect(request -> {
            encabezados.set(request.getHeaders());
            uri.set(request.getURI().toString());
        }).andRespond(withSuccess());

        String publica = storage.subir(archivo("a.jpg", "image/jpeg", JPEG), "galeria");

        assertEquals(LLAVE, encabezados.get().getFirst("apikey"));
        // una llave que no es JWT no se manda como Bearer
        assertNull(encabezados.get().getFirst(HttpHeaders.AUTHORIZATION));
        assertFalse(uri.get().contains(LLAVE) || publica.contains(LLAVE));
    }

    @Test
    void llaveJwtTambienVaComoBearer() {
        RestClient.Builder constructor = RestClient.builder();
        MockRestServiceServer otro = MockRestServiceServer.bindTo(constructor).build();
        SupabaseImagenStorageService conJwt = new SupabaseImagenStorageService(constructor, URL, "privatezone", "eyJabc.def.ghi");
        AtomicReference<HttpHeaders> encabezados = new AtomicReference<>();
        otro.expect(request -> encabezados.set(request.getHeaders())).andRespond(withSuccess());

        conJwt.subir(archivo("a.jpg", "image/jpeg", JPEG), "galeria");

        assertEquals("eyJabc.def.ghi", encabezados.get().getFirst("apikey"));
        assertEquals("Bearer eyJabc.def.ghi", encabezados.get().getFirst(HttpHeaders.AUTHORIZATION));
    }

    @Test
    void errorDeSupabaseDaExcepcionDeNegocioSinLaLlave() {
        servidor.expect(request -> { }).andRespond(withServerError());
        ImagenException e = assertThrows(ImagenException.class,
                () -> storage.subir(archivo("a.jpg", "image/jpeg", JPEG), "galeria"));
        assertEquals("imagen.error.subida", e.getClaves().get(0));
        assertFalse(String.valueOf(e.getMessage()).contains(LLAVE));
    }

    @Test
    void sinConfigurarSeLanzaLaExcepcionDeNegocio() {
        SupabaseImagenStorageService[] sinConfigurar = {
            new SupabaseImagenStorageService("", "privatezone", ""),
            new SupabaseImagenStorageService(URL, "privatezone", ""),
            new SupabaseImagenStorageService("", "privatezone", LLAVE),
            new SupabaseImagenStorageService(null, null, null)};
        for (SupabaseImagenStorageService s : sinConfigurar) {
            assertFalse(s.estaConfigurado());
            ImagenException e = assertThrows(ImagenException.class,
                    () -> s.subir(archivo("a.jpg", "image/jpeg", JPEG), "galeria"));
            assertEquals("imagen.error.noConfigurado", e.getClaves().get(0));
            // borrar sin configurar no hace nada ni falla
            assertDoesNotThrow(() -> s.eliminar(PUBLICO + "galeria/x.jpg"));
        }
        assertTrue(storage.estaConfigurado());
    }

    @Test
    void eliminarBorraPorLaMismaRutaYEsTolerante() {
        AtomicReference<String> uri = new AtomicReference<>();
        AtomicReference<HttpMethod> metodo = new AtomicReference<>();
        servidor.expect(request -> {
            uri.set(request.getURI().toString());
            metodo.set(request.getMethod());
        }).andRespond(withSuccess());
        storage.eliminar(PUBLICO + "galeria/abc.jpg");
        assertEquals(HttpMethod.DELETE, metodo.get());
        assertEquals(URL + "/storage/v1/object/privatezone/galeria/abc.jpg", uri.get());

        // si Supabase falla, solo se registra un aviso
        servidor.reset();
        servidor.expect(request -> { }).andRespond(withServerError());
        assertDoesNotThrow(() -> storage.eliminar(PUBLICO + "galeria/otra.jpg"));

        // URL nula, vacía o de otro origen: no se llama a Supabase
        servidor.reset();
        assertDoesNotThrow(() -> storage.eliminar(null));
        assertDoesNotThrow(() -> storage.eliminar(" "));
        assertDoesNotThrow(() -> storage.eliminar("https://otro.sitio/imagen.jpg"));
        servidor.verify();
    }
}
