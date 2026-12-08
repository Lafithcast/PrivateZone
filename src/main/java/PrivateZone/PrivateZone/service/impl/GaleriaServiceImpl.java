package PrivateZone.PrivateZone.service.impl;

import PrivateZone.PrivateZone.domain.Categoria;
import PrivateZone.PrivateZone.domain.Colaborador;
import PrivateZone.PrivateZone.domain.GaleriaImagen;
import PrivateZone.PrivateZone.dto.GaleriaForm;
import PrivateZone.PrivateZone.repository.CategoriaRepository;
import PrivateZone.PrivateZone.repository.ColaboradorRepository;
import PrivateZone.PrivateZone.repository.GaleriaImagenRepository;
import PrivateZone.PrivateZone.security.AccesoContenido;
import PrivateZone.PrivateZone.service.ContenidoException;
import PrivateZone.PrivateZone.service.GaleriaService;
import PrivateZone.PrivateZone.service.ImagenStorageService;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class GaleriaServiceImpl implements GaleriaService {

    private static final String AREA_SALON = "SALON";
    private static final String CARPETA_IMAGENES = "galeria";
    private static final int MAX_TITULO = 80;
    private static final int MAX_DESCRIPCION = 200;

    private final GaleriaImagenRepository galeriaRepository;
    private final CategoriaRepository categoriaRepository;
    private final ColaboradorRepository colaboradorRepository;
    private final ImagenStorageService imagenStorage;

    public GaleriaServiceImpl(GaleriaImagenRepository galeriaRepository, CategoriaRepository categoriaRepository,
            ColaboradorRepository colaboradorRepository, ImagenStorageService imagenStorage) {
        this.galeriaRepository = galeriaRepository;
        this.categoriaRepository = categoriaRepository;
        this.colaboradorRepository = colaboradorRepository;
        this.imagenStorage = imagenStorage;
    }

    @Override
    @Transactional(readOnly = true)
    public List<GaleriaImagen> getActivas(Long categoriaId) {
        return categoriaId == null
                ? galeriaRepository.findByActivaTrueOrderByOrdenAscCreadaEnDescIdDesc()
                : galeriaRepository.findByActivaTrueAndCategoriaIdOrderByOrdenAscCreadaEnDescIdDesc(categoriaId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Categoria> getCategoriasSalon() {
        return categoriaRepository.findByAreaOrderByIdAsc(AREA_SALON);
    }

    @Override
    @Transactional(readOnly = true)
    public List<GaleriaImagen> getTodas() {
        return galeriaRepository.findAllByOrderByOrdenAscCreadaEnDescIdDesc();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<GaleriaImagen> buscar(Long id) {
        return galeriaRepository.findById(id);
    }

    @Override
    @Transactional
    public GaleriaImagen guardar(Long id, GaleriaForm form, MultipartFile imagen, Authentication autenticacion) {
        GaleriaImagen galeria = id == null ? new GaleriaImagen()
                : galeriaRepository.findById(id).orElseThrow(() -> new ContenidoException("galeriaPortal.error.noExiste"));

        String titulo = form.getTitulo() == null ? "" : form.getTitulo().trim();
        String descripcion = form.getDescripcion() == null ? "" : form.getDescripcion().trim();
        List<String> errores = new ArrayList<>();
        if (titulo.isEmpty() || titulo.length() > MAX_TITULO) {
            errores.add("galeriaPortal.error.titulo");
        }
        if (descripcion.length() > MAX_DESCRIPCION) {
            errores.add("galeriaPortal.error.descripcion");
        }
        Categoria categoria = null;
        if (form.getCategoriaId() != null) {
            categoria = categoriaRepository.findById(form.getCategoriaId()).orElse(null);
            if (categoria == null || !AREA_SALON.equals(categoria.getArea())) {
                errores.add("galeriaPortal.error.categoria");
            }
        }
        if (form.getOrden() != null && form.getOrden() < 0) {
            errores.add("galeriaPortal.error.orden");
        }
        boolean hayImagen = imagen != null && !imagen.isEmpty();
        // al crear la imagen es obligatoria
        if (id == null && !hayImagen) {
            errores.add("galeriaPortal.error.imagenObligatoria");
        }
        if (!errores.isEmpty()) {
            throw new ContenidoException(errores);
        }
        Colaborador usuario = resolverUsuario(autenticacion);

        // la imagen nueva se sube antes de guardar; si guardar falla, se borra para no dejarla huérfana
        String imagenAnterior = galeria.getImagenUrl();
        String imagenNueva = null;
        if (hayImagen) {
            imagenNueva = imagenStorage.subir(imagen, CARPETA_IMAGENES);
            galeria.setImagenUrl(imagenNueva);
        }
        galeria.setTitulo(titulo);
        galeria.setDescripcion(descripcion.isEmpty() ? null : descripcion);
        galeria.setCategoria(categoria);
        galeria.setActiva(form.isActiva());
        galeria.setOrden(form.getOrden() == null ? 0 : form.getOrden());
        if (galeria.getCreadaEn() == null) {
            galeria.setCreadaEn(LocalDateTime.now());
        }
        galeria.setActualizadoPor(usuario);
        galeria.setActualizadoEn(LocalDateTime.now());
        GaleriaImagen guardada;
        try {
            guardada = galeriaRepository.save(galeria);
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
    public GaleriaImagen cambiarActiva(Long id, boolean activa, Authentication autenticacion) {
        GaleriaImagen galeria = galeriaRepository.findById(id)
                .orElseThrow(() -> new ContenidoException("galeriaPortal.error.noExiste"));
        galeria.setActiva(activa);
        galeria.setActualizadoPor(resolverUsuario(autenticacion));
        galeria.setActualizadoEn(LocalDateTime.now());
        return galeriaRepository.save(galeria);
    }

    @Override
    @Transactional
    public void eliminar(Long id, Authentication autenticacion) {
        GaleriaImagen galeria = galeriaRepository.findById(id)
                .orElseThrow(() -> new ContenidoException("galeriaPortal.error.noExiste"));
        galeriaRepository.delete(galeria);
        imagenStorage.eliminar(galeria.getImagenUrl());
    }

    @Override
    public boolean puedeGestionar(Authentication autenticacion) {
        return AccesoContenido.puedeGestionar(autenticacion);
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
