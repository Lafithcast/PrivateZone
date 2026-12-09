package PrivateZone.PrivateZone.service.impl;

import PrivateZone.PrivateZone.domain.Colaborador;
import PrivateZone.PrivateZone.domain.Promocion;
import PrivateZone.PrivateZone.dto.PromocionForm;
import PrivateZone.PrivateZone.dto.PromocionesPortal;
import PrivateZone.PrivateZone.repository.ColaboradorRepository;
import PrivateZone.PrivateZone.repository.PromocionRepository;
import PrivateZone.PrivateZone.security.AccesoContenido;
import PrivateZone.PrivateZone.service.ContenidoException;
import PrivateZone.PrivateZone.service.ImagenStorageService;
import PrivateZone.PrivateZone.service.PromocionPortalService;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class PromocionPortalServiceImpl implements PromocionPortalService {

    // estados calculados de una promoción
    static final String VIGENTE = "VIGENTE";
    static final String PROGRAMADA = "PROGRAMADA";
    static final String VENCIDA = "VENCIDA";
    static final String INACTIVA = "INACTIVA";
    static final String TODAS = "TODAS";

    // íconos de Bootstrap Icons que ya usa el sitio
    private static final List<String> ICONOS = List.of("bi-stars", "bi-cup-straw", "bi-cup-hot", "bi-egg-fried",
            "bi-cake2", "bi-scissors", "bi-person-badge", "bi-flower2");

    // áreas a las que puede pertenecer una promoción
    private static final List<String> AREAS = List.of("CAFE", "SALON");

    private static final String CARPETA_IMAGENES = "promociones";
    private static final int MAX_ETIQUETA = 60;
    private static final int MAX_TITULO = 100;
    private static final int MAX_DESCRIPCION = 300;

    private final PromocionRepository promocionRepository;
    private final ColaboradorRepository colaboradorRepository;
    private final ImagenStorageService imagenStorage;

    public PromocionPortalServiceImpl(PromocionRepository promocionRepository,
            ColaboradorRepository colaboradorRepository, ImagenStorageService imagenStorage) {
        this.promocionRepository = promocionRepository;
        this.colaboradorRepository = colaboradorRepository;
        this.imagenStorage = imagenStorage;
    }

    @Override
    @Transactional(readOnly = true)
    public PromocionesPortal getPromociones(String filtro) {
        // List.of no admite null en contains, por eso se revisa antes
        String aplicado = filtro != null && List.of(VIGENTE, PROGRAMADA, VENCIDA, INACTIVA).contains(filtro) ? filtro : TODAS;
        LocalDate hoy = LocalDate.now();
        PromocionesPortal portal = new PromocionesPortal();
        portal.setFiltro(aplicado);

        List<Promocion> todas = new ArrayList<>(promocionRepository.findAll());
        todas.sort(Comparator.comparing((Promocion p) -> p.getOrden() == null ? 0 : p.getOrden())
                .thenComparing(Promocion::getId));
        portal.setTotal(todas.size());
        for (Promocion p : todas) {
            String estado = calcularEstado(p, hoy);
            switch (estado) {
                case VIGENTE -> portal.setVigentes(portal.getVigentes() + 1);
                case PROGRAMADA -> portal.setProgramadas(portal.getProgramadas() + 1);
                case VENCIDA -> portal.setVencidas(portal.getVencidas() + 1);
                default -> portal.setInactivas(portal.getInactivas() + 1);
            }
            if (!TODAS.equals(aplicado) && !aplicado.equals(estado)) {
                continue;
            }
            PromocionesPortal.Fila fila = new PromocionesPortal.Fila();
            fila.setPromocion(p);
            fila.setEstado(estado);
            fila.setEstadoClase(claseEstado(estado));
            portal.getPromociones().add(fila);
        }
        return portal;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Promocion> buscar(Long id) {
        return promocionRepository.findById(id);
    }

    @Override
    public List<String> getIconos() {
        return ICONOS;
    }

    @Override
    @Transactional
    public Promocion guardar(Long id, PromocionForm form, MultipartFile imagen, Authentication autenticacion) {
        Promocion promocion = id == null ? new Promocion()
                : promocionRepository.findById(id).orElseThrow(() -> new ContenidoException("promoPortal.error.noExiste"));

        String etiqueta = recortar(form.getEtiqueta());
        String titulo = recortar(form.getTitulo());
        String descripcion = recortar(form.getDescripcion());
        List<String> errores = new ArrayList<>();
        if (etiqueta.isEmpty() || etiqueta.length() > MAX_ETIQUETA) {
            errores.add("promoPortal.error.etiqueta");
        }
        if (titulo.isEmpty() || titulo.length() > MAX_TITULO) {
            errores.add("promoPortal.error.titulo");
        }
        if (descripcion.length() > MAX_DESCRIPCION) {
            errores.add("promoPortal.error.descripcion");
        }
        if (form.getPrecio() == null || form.getPrecio() <= 0) {
            errores.add("promoPortal.error.precio");
        } else if (form.getPrecioAnterior() != null && form.getPrecioAnterior() <= form.getPrecio()) {
            errores.add("promoPortal.error.precioAnterior");
        }
        if (form.getIcono() == null || !ICONOS.contains(form.getIcono())) {
            errores.add("promoPortal.error.icono");
        }
        if (form.getArea() == null || !AREAS.contains(form.getArea())) {
            errores.add("promoPortal.error.area");
        }
        if (form.getOrden() != null && form.getOrden() < 0) {
            errores.add("promoPortal.error.orden");
        }
        if (form.getFechaInicio() != null && form.getFechaFin() != null && form.getFechaFin().isBefore(form.getFechaInicio())) {
            errores.add("promoPortal.error.fechas");
        }
        if (!errores.isEmpty()) {
            throw new ContenidoException(errores);
        }
        Colaborador usuario = resolverUsuario(autenticacion);

        // la imagen nueva se sube antes de guardar; si guardar falla, se borra para no dejarla huérfana
        String imagenAnterior = promocion.getImagenUrl();
        String imagenNueva = null;
        if (imagen != null && !imagen.isEmpty()) {
            imagenNueva = imagenStorage.subir(imagen, CARPETA_IMAGENES);
            promocion.setImagenUrl(imagenNueva);
        }
        promocion.setEtiqueta(etiqueta);
        promocion.setTitulo(titulo);
        promocion.setDescripcion(descripcion.isEmpty() ? null : descripcion);
        promocion.setPrecio(form.getPrecio());
        promocion.setPrecioAnterior(form.getPrecioAnterior());
        promocion.setIcono(form.getIcono());
        promocion.setArea(form.getArea());
        promocion.setActiva(form.isActiva());
        promocion.setOrden(form.getOrden() == null ? 0 : form.getOrden());
        promocion.setFechaInicio(form.getFechaInicio());
        promocion.setFechaFin(form.getFechaFin());
        promocion.setActualizadoPor(usuario);
        promocion.setActualizadoEn(LocalDateTime.now());
        Promocion guardada;
        try {
            guardada = promocionRepository.save(promocion);
        } catch (RuntimeException e) {
            imagenStorage.eliminar(imagenNueva);
            throw e;
        }
        // al reemplazar la imagen se borra la anterior
        if (imagenNueva != null && imagenAnterior != null) {
            imagenStorage.eliminar(imagenAnterior);
        }
        return guardada;
    }

    @Override
    @Transactional
    public Promocion cambiarActiva(Long id, boolean activa, Authentication autenticacion) {
        Promocion promocion = promocionRepository.findById(id)
                .orElseThrow(() -> new ContenidoException("promoPortal.error.noExiste"));
        promocion.setActiva(activa);
        promocion.setActualizadoPor(resolverUsuario(autenticacion));
        promocion.setActualizadoEn(LocalDateTime.now());
        return promocionRepository.save(promocion);
    }

    @Override
    @Transactional
    public void eliminar(Long id, Authentication autenticacion) {
        Promocion promocion = promocionRepository.findById(id)
                .orElseThrow(() -> new ContenidoException("promoPortal.error.noExiste"));
        promocionRepository.delete(promocion);
        imagenStorage.eliminar(promocion.getImagenUrl());
    }

    @Override
    public boolean puedeGestionar(Authentication autenticacion) {
        return AccesoContenido.puedeGestionar(autenticacion);
    }

    // inactiva primero; luego programada (aún no empieza), vencida (ya terminó) o vigente
    static String calcularEstado(Promocion p, LocalDate hoy) {
        if (!p.isActiva()) {
            return INACTIVA;
        }
        if (p.getFechaInicio() != null && p.getFechaInicio().isAfter(hoy)) {
            return PROGRAMADA;
        }
        if (p.getFechaFin() != null && p.getFechaFin().isBefore(hoy)) {
            return VENCIDA;
        }
        return VIGENTE;
    }

    private static String claseEstado(String estado) {
        return switch (estado) {
            case VIGENTE -> "pz-res-confirmada";
            case PROGRAMADA -> "pz-res-curso";
            case VENCIDA -> "pz-res-cancelada";
            default -> "pz-res-otro";
        };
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
