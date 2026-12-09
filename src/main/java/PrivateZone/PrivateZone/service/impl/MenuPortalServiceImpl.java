package PrivateZone.PrivateZone.service.impl;

import PrivateZone.PrivateZone.domain.Categoria;
import PrivateZone.PrivateZone.domain.Colaborador;
import PrivateZone.PrivateZone.domain.Producto;
import PrivateZone.PrivateZone.domain.Servicio;
import PrivateZone.PrivateZone.dto.ProductoForm;
import PrivateZone.PrivateZone.dto.ServicioForm;
import PrivateZone.PrivateZone.repository.CategoriaRepository;
import PrivateZone.PrivateZone.repository.ColaboradorRepository;
import PrivateZone.PrivateZone.repository.ProductoRepository;
import PrivateZone.PrivateZone.repository.ServicioRepository;
import PrivateZone.PrivateZone.service.ContenidoException;
import PrivateZone.PrivateZone.service.ImagenStorageService;
import PrivateZone.PrivateZone.service.MenuPortalService;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class MenuPortalServiceImpl implements MenuPortalService {

    static final String AREA_CAFE = "CAFE";
    static final String AREA_SALON = "SALON";
    static final String CARPETA_PRODUCTOS = "productos";
    static final String CARPETA_SERVICIOS = "servicios";

    // puesto de las especialistas que atienden cada categoría del Salón (la misma regla del script SQL);
    // una categoría que no está aquí queda sin especialistas
    static final Map<String, String> PUESTO_POR_CATEGORIA = Map.of(
            "Corte y Estilismo", "Estilista",
            "Barbería y Peluquería", "Estilista",
            "Uñas", "Especialista en uñas");

    private final ProductoRepository productoRepository;
    private final ServicioRepository servicioRepository;
    private final CategoriaRepository categoriaRepository;
    private final ColaboradorRepository colaboradorRepository;
    private final ImagenStorageService imagenStorage;

    public MenuPortalServiceImpl(ProductoRepository productoRepository, ServicioRepository servicioRepository,
            CategoriaRepository categoriaRepository, ColaboradorRepository colaboradorRepository,
            ImagenStorageService imagenStorage) {
        this.productoRepository = productoRepository;
        this.servicioRepository = servicioRepository;
        this.categoriaRepository = categoriaRepository;
        this.colaboradorRepository = colaboradorRepository;
        this.imagenStorage = imagenStorage;
    }

    // ---------- Listas ----------

    @Override
    @Transactional(readOnly = true)
    public List<Producto> getProductos(Long categoriaId, Boolean disponible) {
        return productoRepository.findAllByOrderByNombreAsc().stream()
                .filter(p -> categoriaId == null || categoriaId.equals(p.getCategoria().getId()))
                .filter(p -> disponible == null || disponible == p.isDisponible())
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Servicio> getServicios(Long categoriaId, Boolean disponible) {
        return servicioRepository.findTodosConEspecialistas().stream()
                .filter(s -> categoriaId == null || categoriaId.equals(s.getCategoria().getId()))
                .filter(s -> disponible == null || disponible == s.isDisponible())
                .toList();
    }

    // ---------- Precio y disponibilidad ----------

    @Override
    @Transactional
    public void actualizarPrecioProducto(Long id, Integer precio, Authentication autenticacion) {
        validarPrecio(precio);
        Producto p = producto(id);
        Colaborador usuario = resolverUsuario(autenticacion);
        p.setPrecio(precio);
        p.setActualizadoPor(usuario);
        p.setActualizadoEn(LocalDateTime.now());
        productoRepository.save(p);
    }

    @Override
    @Transactional
    public void actualizarPrecioServicio(Long id, Integer precio, Authentication autenticacion) {
        validarPrecio(precio);
        Servicio s = servicio(id);
        Colaborador usuario = resolverUsuario(autenticacion);
        s.setPrecio(precio);
        s.setActualizadoPor(usuario);
        s.setActualizadoEn(LocalDateTime.now());
        servicioRepository.save(s);
    }

    @Override
    @Transactional
    public void cambiarDisponibleProducto(Long id, boolean disponible, Authentication autenticacion) {
        Producto p = producto(id);
        p.setDisponible(disponible);
        p.setActualizadoPor(resolverUsuario(autenticacion));
        p.setActualizadoEn(LocalDateTime.now());
        productoRepository.save(p);
    }

    @Override
    @Transactional
    public void cambiarDisponibleServicio(Long id, boolean disponible, Authentication autenticacion) {
        Servicio s = servicio(id);
        s.setDisponible(disponible);
        s.setActualizadoPor(resolverUsuario(autenticacion));
        s.setActualizadoEn(LocalDateTime.now());
        servicioRepository.save(s);
    }

    // ---------- Agregar ----------

    @Override
    @Transactional
    public Producto crearProducto(ProductoForm form, MultipartFile imagen, Authentication autenticacion) {
        String nombre = recortar(form.getNombre());
        String descripcion = recortar(form.getDescripcion());
        List<String> errores = new ArrayList<>();
        validarTextos(nombre, descripcion, errores);
        if (!nombre.isEmpty() && productoRepository.existsByNombreIgnoreCase(nombre)) {
            errores.add("menuPortal.error.nombreRepetido");
        }
        Categoria categoria = categoria(form.getCategoriaId(), AREA_CAFE, errores);
        if (!precioValido(form.getPrecio())) {
            errores.add("portal.productos.error.precio");
        }
        if (!errores.isEmpty()) {
            throw new ContenidoException(errores);
        }
        Colaborador usuario = resolverUsuario(autenticacion);

        Producto p = new Producto(nombre, descripcion.isEmpty() ? null : descripcion, form.getPrecio(), categoria);
        p.setParaLlevar(form.isParaLlevar());
        p.setDisponible(form.isDisponible());
        p.setActualizadoPor(usuario);
        p.setActualizadoEn(LocalDateTime.now());
        String url = subirImagen(imagen, CARPETA_PRODUCTOS);
        p.setImagenUrl(url);
        return guardarConImagen(() -> productoRepository.save(p), url);
    }

    @Override
    @Transactional
    public Servicio crearServicio(ServicioForm form, MultipartFile imagen, Authentication autenticacion) {
        String nombre = recortar(form.getNombre());
        String descripcion = recortar(form.getDescripcion());
        List<String> errores = new ArrayList<>();
        validarTextos(nombre, descripcion, errores);
        if (!nombre.isEmpty() && servicioRepository.existsByNombreIgnoreCase(nombre)) {
            errores.add("menuPortal.error.nombreRepetido");
        }
        Categoria categoria = categoria(form.getCategoriaId(), AREA_SALON, errores);
        Integer duracion = form.getDuracionMinutos();
        if (duracion == null || duracion < DURACION_MINIMA || duracion > DURACION_MAXIMA) {
            errores.add("menuPortal.error.duracion");
        }
        if (!precioValido(form.getPrecio())) {
            errores.add("portal.productos.error.precio");
        }
        if (!errores.isEmpty()) {
            throw new ContenidoException(errores);
        }
        Colaborador usuario = resolverUsuario(autenticacion);

        Servicio s = new Servicio(nombre, descripcion.isEmpty() ? null : descripcion, duracion, form.getPrecio(), categoria);
        s.getEspecialistas().addAll(especialistasPara(categoria));
        s.setActualizadoPor(usuario);
        s.setActualizadoEn(LocalDateTime.now());
        String url = subirImagen(imagen, CARPETA_SERVICIOS);
        s.setImagenUrl(url);
        return guardarConImagen(() -> servicioRepository.save(s), url);
    }

    @Override
    public boolean almacenamientoConfigurado() {
        return imagenStorage.estaConfigurado();
    }

    // colaboradoras activas del Salón cuyo puesto atiende la categoría
    List<Colaborador> especialistasPara(Categoria categoria) {
        String puesto = PUESTO_POR_CATEGORIA.get(categoria.getNombre());
        if (puesto == null) {
            return List.of();
        }
        return colaboradorRepository.findByAreaOrderByIdAsc(AREA_SALON).stream()
                .filter(c -> "ACTIVO".equals(c.getEstado()) && puesto.equalsIgnoreCase(c.getPuesto()))
                .toList();
    }

    // ---------- Apoyo ----------

    private Producto producto(Long id) {
        Producto p = id == null ? null : productoRepository.findById(id).orElse(null);
        if (p == null) {
            throw new ContenidoException("portal.productos.error.noExiste");
        }
        return p;
    }

    private Servicio servicio(Long id) {
        Servicio s = id == null ? null : servicioRepository.findById(id).orElse(null);
        if (s == null) {
            throw new ContenidoException("menuPortal.error.servicioNoExiste");
        }
        return s;
    }

    private Categoria categoria(Long id, String area, List<String> errores) {
        Categoria c = id == null ? null : categoriaRepository.findById(id).orElse(null);
        if (c == null || !area.equals(c.getArea())) {
            errores.add("menuPortal.error.categoria");
            return null;
        }
        return c;
    }

    private static void validarTextos(String nombre, String descripcion, List<String> errores) {
        if (nombre.isEmpty() || nombre.length() > MAX_NOMBRE) {
            errores.add("menuPortal.error.nombre");
        }
        if (descripcion.length() > MAX_DESCRIPCION) {
            errores.add("menuPortal.error.descripcion");
        }
    }

    private static boolean precioValido(Integer precio) {
        return precio != null && precio >= PRECIO_MINIMO && precio <= PRECIO_MAXIMO;
    }

    private static void validarPrecio(Integer precio) {
        if (!precioValido(precio)) {
            throw new ContenidoException("portal.productos.error.precio");
        }
    }

    // la imagen es opcional; si viene, se sube antes de guardar (lanza ImagenException si no se puede)
    private String subirImagen(MultipartFile imagen, String carpeta) {
        return imagen == null || imagen.isEmpty() ? null : imagenStorage.subir(imagen, carpeta);
    }

    // si guardar falla, se borra la imagen recién subida para no dejarla huérfana
    private <T> T guardarConImagen(Supplier<T> guardar, String url) {
        try {
            return guardar.get();
        } catch (RuntimeException e) {
            if (url != null) {
                imagenStorage.eliminar(url);
            }
            throw e;
        }
    }

    private static String recortar(String texto) {
        return texto == null ? "" : texto.trim();
    }

    private Colaborador resolverUsuario(Authentication autenticacion) {
        Colaborador usuario = autenticacion == null ? null
                : colaboradorRepository.findByCorreo(autenticacion.getName()).orElse(null);
        if (usuario == null) {
            throw new ContenidoException("contenido.error.usuario");
        }
        return usuario;
    }
}
