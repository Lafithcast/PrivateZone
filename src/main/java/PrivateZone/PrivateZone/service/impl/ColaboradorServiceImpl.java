package PrivateZone.PrivateZone.service.impl;

import PrivateZone.PrivateZone.domain.Colaborador;
import PrivateZone.PrivateZone.repository.ColaboradorRepository;
import PrivateZone.PrivateZone.service.ColaboradorService;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ColaboradorServiceImpl implements ColaboradorService {

    private final ColaboradorRepository colaboradorRepository;

    public ColaboradorServiceImpl(ColaboradorRepository colaboradorRepository) {
        this.colaboradorRepository = colaboradorRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Colaborador> getColaboradoresPorArea(String area) {
        return colaboradorRepository.findByAreaOrderByIdAsc(area);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Colaborador> getColaboradores() {
        return colaboradorRepository.findAllByOrderByAreaAscNombreAsc();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Colaborador> buscarPorId(Long id) {
        return colaboradorRepository.findById(id);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Colaborador> buscarPorCorreo(String correo) {
        return colaboradorRepository.findByCorreo(correo);
    }

    @Override
    @Transactional
    public Colaborador guardar(Colaborador colaborador) {
        return colaboradorRepository.save(colaborador);
    }

    @Override
    @Transactional(readOnly = true)
    public long contarAdministradoresActivos() {
        return colaboradorRepository.countByRol_CodigoAndEstadoAndPasswordIsNotNull("ADMIN", "ACTIVO");
    }
}
