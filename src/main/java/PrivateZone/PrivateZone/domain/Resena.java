package PrivateZone.PrivateZone.domain;

import jakarta.persistence.*;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

// reseña de un servicio del Salón; nace PENDIENTE y solo se publica cuando el personal la aprueba
@Data
@Entity
@Table(name = "resena")
public class Resena implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "servicio_id")
    private Servicio servicio;

    @Column(nullable = false, length = 80)
    private String nombre;

    // de 1 a 5
    @Column(nullable = false)
    private int calificacion;

    @Column(nullable = false, length = 500)
    private String comentario;

    // PENDIENTE, APROBADA o RECHAZADA
    @Column(nullable = false, length = 10)
    private String estado = "PENDIENTE";

    @Column(name = "creada_en", nullable = false)
    private LocalDateTime creadaEn;

    // quien la moderó; null mientras está pendiente
    @ManyToOne
    @JoinColumn(name = "moderada_por")
    private Colaborador moderadaPor;

    @Column(name = "moderada_en")
    private LocalDateTime moderadaEn;
}
