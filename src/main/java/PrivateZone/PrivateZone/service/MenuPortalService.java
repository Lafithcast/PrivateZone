package PrivateZone.PrivateZone.service;

import PrivateZone.PrivateZone.domain.Producto;
import PrivateZone.PrivateZone.domain.Servicio;
import PrivateZone.PrivateZone.dto.ProductoForm;
import PrivateZone.PrivateZone.dto.ServicioForm;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.web.multipart.MultipartFile;

// pantalla "Menú y servicios" del portal: pestaña Café (productos) y pestaña Salón (servicios).
// Los errores se lanzan como ContenidoException con las claves de messages.properties.
public interface MenuPortalService {

    int PRECIO_MINIMO = 1;
    int PRECIO_MAXIMO = 1_000_000;
    int DURACION_MINIMA = 15;
    int DURACION_MAXIMA = 480;
    int MAX_NOMBRE = 80;
    int MAX_DESCRIPCION = 200;

    // filtros opcionales: null = todas las categorías / todos los estados
    List<Producto> getProductos(Long categoriaId, Boolean disponible);

    List<Servicio> getServicios(Long categoriaId, Boolean disponible);

    void actualizarPrecioProducto(Long id, Integer precio, Authentication autenticacion);

    void actualizarPrecioServicio(Long id, Integer precio, Authentication autenticacion);

    void cambiarDisponibleProducto(Long id, boolean disponible, Authentication autenticacion);

    void cambiarDisponibleServicio(Long id, boolean disponible, Authentication autenticacion);

    Producto crearProducto(ProductoForm form, MultipartFile imagen, Authentication autenticacion);

    Servicio crearServicio(ServicioForm form, MultipartFile imagen, Authentication autenticacion);

    boolean almacenamientoConfigurado();
}
