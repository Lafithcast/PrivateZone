/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */

package PrivateZone.PrivateZone.service.impl;

import PrivateZone.PrivateZone.domain.Producto;
import PrivateZone.PrivateZone.repository.ProductoRepository;
import PrivateZone.PrivateZone.service.CafeException;
import PrivateZone.PrivateZone.service.ProductoService;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 *
 * @author mafer
 */
@Service
public class ProductoServiceImpl implements ProductoService {

    // precio en colones: al menos ₡1 y un tope para atrapar errores de digitación
    static final int PRECIO_MINIMO = 1;
    static final int PRECIO_MAXIMO = 1_000_000;

    private final ProductoRepository productoRepository;

    public ProductoServiceImpl(ProductoRepository productoRepository) {
        this.productoRepository = productoRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Producto> getProductos() {
        return productoRepository.findAllByOrderByNombreAsc();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Producto> getProductosPorCategoria(Long categoriaId) {
        return productoRepository.findByCategoriaIdOrderByNombreAsc(categoriaId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Producto> getProductosDisponibles() {
        return productoRepository.findByDisponibleTrueOrderByNombreAsc();
    }

    @Override
    @Transactional
    public void actualizarPrecio(Long id, Integer precio) {
        if (precio == null || precio < PRECIO_MINIMO || precio > PRECIO_MAXIMO) {
            throw new CafeException("portal.productos.error.precio");
        }
        Producto p = (id == null ? Optional.<Producto>empty() : productoRepository.findById(id))
                .orElseThrow(() -> new CafeException("portal.productos.error.noExiste"));
        p.setPrecio(precio);
        productoRepository.save(p);
    }
}