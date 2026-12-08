package PrivateZone.PrivateZone.service;

import PrivateZone.PrivateZone.domain.Colaborador;

// recuperar contraseña (HU-30) e invitar colaboradores: ambos usan un enlace de un solo uso enviado por correo
public interface RecuperacionService {

    // si el correo pertenece a un colaborador activo con acceso, le envía el enlace; si no, no hace nada (sin avisar)
    void solicitarRecuperacion(String correo);

    // envía a un colaborador nuevo el enlace para que elija su contraseña
    void enviarInvitacion(Colaborador colaborador);

    boolean tokenValido(String token);

    // guarda la contraseña nueva (ya validada) y deja el token usado; false si el token no sirve
    boolean restablecer(String token, String password);
}
