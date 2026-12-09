package PrivateZone.PrivateZone.service.impl;

import PrivateZone.PrivateZone.domain.Colaborador;
import PrivateZone.PrivateZone.domain.Producto;
import PrivateZone.PrivateZone.domain.Recomendacion;
import PrivateZone.PrivateZone.dto.BaristaRecomendacion;
import PrivateZone.PrivateZone.repository.ColaboradorRepository;
import PrivateZone.PrivateZone.repository.ProductoRepository;
import PrivateZone.PrivateZone.repository.RecomendacionRepository;
import PrivateZone.PrivateZone.service.CafeException;
import PrivateZone.PrivateZone.service.RecomendacionService;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RecomendacionServiceImpl implements RecomendacionService {

    static final String AREA_CAFE = "CAFE";
    private static final String ACTIVO = "ACTIVO";

    private final RecomendacionRepository recomendacionRepository;
    private final ColaboradorRepository colaboradorRepository;
    private final ProductoRepository productoRepository;

    public RecomendacionServiceImpl(RecomendacionRepository recomendacionRepository,
            ColaboradorRepository colaboradorRepository, ProductoRepository productoRepository) {
        this.recomendacionRepository = recomendacionRepository;
        this.colaboradorRepository = colaboradorRepository;
        this.productoRepository = productoRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<BaristaRecomendacion> getEquipoCafe() {
        List<Colaborador> baristas = new ArrayList<>();
        for (Colaborador c : colaboradorRepository.findByAreaOrderByIdAsc(AREA_CAFE)) {
            if (ACTIVO.equals(c.getEstado())) {
                baristas.add(c);
            }
        }
        Map<Long, Producto> porBarista = new HashMap<>();
        if (!baristas.isEmpty()) {
            for (Recomendacion r : recomendacionRepository.findByColaboradorIdIn(
                    baristas.stream().map(Colaborador::getId).toList())) {
                porBarista.put(r.getColaboradorId(), r.getProducto());
            }
        }
        List<BaristaRecomendacion> equipo = new ArrayList<>();
        for (Colaborador b : baristas) {
            equipo.add(new BaristaRecomendacion(b, porBarista.get(b.getId())));
        }
        return equipo;
    }

    @Override
    @Transactional
    public void guardar(Long colaboradorId, Long productoId) {
        Colaborador barista = colaboradorId == null ? null
                : colaboradorRepository.findById(colaboradorId).orElse(null);
        if (barista == null || !AREA_CAFE.equals(barista.getArea())) {
            throw new CafeException("recomendacion.error.barista");
        }
        if (productoId == null) {
            recomendacionRepository.deleteById(colaboradorId);
            return;
        }
        Producto producto = productoRepository.findById(productoId)
                .orElseThrow(() -> new CafeException("recomendacion.error.producto"));
        Recomendacion r = recomendacionRepository.findById(colaboradorId).orElseGet(Recomendacion::new);
        r.setColaboradorId(colaboradorId);
        r.setColaborador(barista);
        r.setProducto(producto);
        recomendacionRepository.save(r);
    }
}
