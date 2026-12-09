package PrivateZone.PrivateZone.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

class MenuPortalServiceImplTest {

    private ProductoRepository productos;
    private ServicioRepository servicios;
    private CategoriaRepository categorias;
    private ColaboradorRepository colaboradores;
    private ImagenStorageService imagenes;
    private MenuPortalServiceImpl servicio;
    private Authentication admin;
    private Colaborador usuario;
    private Categoria bebidas;
    private Categoria unas;

    @BeforeEach
    void preparar() {
        productos = mock(ProductoRepository.class);
        servicios = mock(ServicioRepository.class);
        categorias = mock(CategoriaRepository.class);
        colaboradores = mock(ColaboradorRepository.class);
        imagenes = mock(ImagenStorageService.class);
        servicio = new MenuPortalServiceImpl(productos, servicios, categorias, colaboradores, imagenes);

        admin = new UsernamePasswordAuthenticationToken("admin@privatezone.cr", null, List.of());
        usuario = colaborador(6L, "ADMIN", "Administrador", "Administrador");
        when(colaboradores.findByCorreo("admin@privatezone.cr")).thenReturn(Optional.of(usuario));

        bebidas = new Categoria("CAFE", "Espresso y métodos", null, 1800, null);
        bebidas.setId(1L);
        unas = new Categoria("SALON", "Uñas", null, 7000, null);
        unas.setId(6L);
        when(categorias.findById(1L)).thenReturn(Optional.of(bebidas));
        when(categorias.findById(6L)).thenReturn(Optional.of(unas));
    }

    private static Colaborador colaborador(Long id, String area, String nombre, String puesto) {
        Colaborador c = new Colaborador();
        c.setId(id);
        c.setArea(area);
        c.setNombre(nombre);
        c.setPuesto(puesto);
        c.setEstado("ACTIVO");
        return c;
    }

    private static Producto producto(boolean disponible, Categoria categoria) {
        Producto p = new Producto("Latte", null, 2900, categoria);
        p.setDisponible(disponible);
        return p;
    }

    @Test
    void filtraProductosPorCategoriaYDisponibilidad() {
        Categoria reposteria = new Categoria("CAFE", "Repostería", null, 2200, null);
        reposteria.setId(3L);
        Producto activo = producto(true, bebidas);
        Producto pausado = producto(false, bebidas);
        Producto otro = producto(true, reposteria);
        when(productos.findAllByOrderByNombreAsc()).thenReturn(List.of(activo, pausado, otro));

        assertEquals(3, servicio.getProductos(null, null).size());
        assertEquals(List.of(activo, pausado), servicio.getProductos(1L, null));
        assertEquals(List.of(pausado), servicio.getProductos(null, false));
        assertEquals(List.of(activo), servicio.getProductos(1L, true));
    }

    @Test
    void cambiarPrecioGuardaQuienYCuando() {
        Producto p = producto(true, bebidas);
        when(productos.findById(1L)).thenReturn(Optional.of(p));

        servicio.actualizarPrecioProducto(1L, 3100, admin);

        assertEquals(3100, p.getPrecio());
        assertEquals(usuario, p.getActualizadoPor());
        assertNotNull(p.getActualizadoEn());
        verify(productos).save(p);
    }

    @Test
    void rechazaPreciosInvalidosEIdsInexistentes() {
        for (Integer precio : new Integer[] {-500, 0, null, 1_000_001}) {
            ContenidoException e = assertThrows(ContenidoException.class, () -> servicio.actualizarPrecioServicio(1L, precio, admin));
            assertEquals("portal.productos.error.precio", e.getClaves().get(0));
        }
        when(productos.findById(404L)).thenReturn(Optional.empty());
        assertEquals("portal.productos.error.noExiste",
                assertThrows(ContenidoException.class, () -> servicio.actualizarPrecioProducto(404L, 2000, admin)).getClaves().get(0));
        assertEquals("menuPortal.error.servicioNoExiste",
                assertThrows(ContenidoException.class, () -> servicio.cambiarDisponibleServicio(null, true, admin)).getClaves().get(0));
        verify(productos, never()).save(any());
        verify(servicios, never()).save(any());
    }

    @Test
    void pausarYActivarUnServicio() {
        Servicio s = new Servicio("Manicura", null, 45, 7000, unas);
        when(servicios.findById(7L)).thenReturn(Optional.of(s));

        servicio.cambiarDisponibleServicio(7L, false, admin);
        assertFalse(s.isDisponible());
        servicio.cambiarDisponibleServicio(7L, true, admin);
        assertTrue(s.isDisponible());
        assertEquals(usuario, s.getActualizadoPor());
    }

    @Test
    void agregaUnProductoSinImagen() {
        ProductoForm form = new ProductoForm();
        form.setNombre("  Cold brew ");
        form.setCategoriaId(1L);
        form.setPrecio(2500);
        form.setParaLlevar(false);
        when(productos.save(any())).thenAnswer(i -> i.getArgument(0));

        Producto p = servicio.crearProducto(form, null, admin);

        assertEquals("Cold brew", p.getNombre());
        assertNull(p.getDescripcion());
        assertEquals(bebidas, p.getCategoria());
        assertFalse(p.isParaLlevar());
        assertTrue(p.isDisponible());
        assertNull(p.getImagenUrl());
        assertEquals(usuario, p.getActualizadoPor());
        verify(imagenes, never()).subir(any(), anyString());
    }

    @Test
    void validaElFormularioDeProducto() {
        ProductoForm form = new ProductoForm();
        form.setNombre("Latte");
        form.setCategoriaId(6L); // categoría del Salón: no vale para un producto
        form.setPrecio(0);
        when(productos.existsByNombreIgnoreCase("Latte")).thenReturn(true);

        ContenidoException e = assertThrows(ContenidoException.class, () -> servicio.crearProducto(form, null, admin));

        assertEquals(List.of("menuPortal.error.nombreRepetido", "menuPortal.error.categoria", "portal.productos.error.precio"), e.getClaves());
        verify(productos, never()).save(any());
    }

    @Test
    void agregaUnServicioConImagenYEspecialistasSegunElPuesto() {
        Colaborador beverly = colaborador(4L, "SALON", "Beverly", "Especialista en uñas");
        Colaborador daysi = colaborador(3L, "SALON", "Daysi", "Estilista");
        when(colaboradores.findByAreaOrderByIdAsc("SALON")).thenReturn(List.of(daysi, beverly));
        MockMultipartFile foto = new MockMultipartFile("imagen", "unas.jpg", "image/jpeg", new byte[] {1, 2, 3});
        when(imagenes.subir(foto, "servicios")).thenReturn("https://cdn/servicios/unas.jpg");
        when(servicios.save(any())).thenAnswer(i -> i.getArgument(0));
        ServicioForm form = new ServicioForm();
        form.setNombre("Uñas acrílicas");
        form.setCategoriaId(6L);
        form.setDuracionMinutos(90);
        form.setPrecio(16000);

        Servicio s = servicio.crearServicio(form, foto, admin);

        assertEquals("https://cdn/servicios/unas.jpg", s.getImagenUrl());
        assertEquals(1, s.getEspecialistas().size());
        assertTrue(s.getEspecialistas().contains(beverly));
        assertEquals(90, s.getDuracionMinutos());
    }

    @Test
    void siGuardarFallaSeBorraLaImagenSubida() {
        MockMultipartFile foto = new MockMultipartFile("imagen", "x.jpg", "image/jpeg", new byte[] {1});
        when(imagenes.subir(foto, "productos")).thenReturn("https://cdn/productos/x.jpg");
        when(productos.save(any())).thenThrow(new IllegalStateException("bd caída"));
        ProductoForm form = new ProductoForm();
        form.setNombre("Mocha");
        form.setCategoriaId(1L);
        form.setPrecio(3000);

        assertThrows(IllegalStateException.class, () -> servicio.crearProducto(form, foto, admin));
        verify(imagenes).eliminar("https://cdn/productos/x.jpg");
    }

    @Test
    void validaLaDuracionDelServicio() {
        ServicioForm form = new ServicioForm();
        form.setNombre("Express");
        form.setCategoriaId(6L);
        form.setPrecio(5000);
        for (Integer minutos : new Integer[] {null, 10, 481}) {
            form.setDuracionMinutos(minutos);
            ContenidoException e = assertThrows(ContenidoException.class, () -> servicio.crearServicio(form, null, admin));
            assertEquals(List.of("menuPortal.error.duracion"), e.getClaves());
        }
        ArgumentCaptor<Servicio> nunca = ArgumentCaptor.forClass(Servicio.class);
        verify(servicios, never()).save(nunca.capture());
    }

    @Test
    void unaCategoriaSinPuestoQuedaSinEspecialistas() {
        Categoria faciales = new Categoria("SALON", "Tratamientos Faciales", null, 18000, null);
        assertTrue(servicio.especialistasPara(faciales).isEmpty());
    }
}
