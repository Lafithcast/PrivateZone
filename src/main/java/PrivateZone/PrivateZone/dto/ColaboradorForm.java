package PrivateZone.PrivateZone.dto;

import lombok.Data;

// datos del formulario de crear / editar colaborador
@Data
public class ColaboradorForm {

    private Long id;
    private String nombre;
    private String correo;
    private String area;
    private String puesto;
    private Long rolId;

    // al crear: enviar el correo de invitación para que la persona elija su contraseña
    private boolean invitar = true;
}
