package PrivateZone.PrivateZone.service;

import PrivateZone.PrivateZone.domain.Colaborador;
import java.util.List;
import java.util.Optional;

public interface ColaboradorService {

    List<Colaborador> getColaboradoresPorArea(String area);

    // todos los colaboradores, ordenados por área y nombre, con su rol cargado
    List<Colaborador> getColaboradores();

    Optional<Colaborador> buscarPorId(Long id);

    Optional<Colaborador> buscarPorCorreo(String correo);

    Colaborador guardar(Colaborador colaborador);

    // administradores activos con contraseña (los que realmente pueden entrar al portal)
    long contarAdministradoresActivos();
}
