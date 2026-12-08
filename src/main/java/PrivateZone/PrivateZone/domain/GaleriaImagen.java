package PrivateZone.PrivateZone.domain;

import jakarta.persistence.*;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

// imagen de la galería del Salón; la imagen vive en Supabase y aquí se guarda su URL pública
@Data
@Entity
@Table(name = "galeria_imagen")
public class GaleriaImagen implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 80)
    private String titulo;

    @Column(length = 200)
    private String descripcion;

    @Column(name = "imagen_url", nullable = false, length = 300)
    private String imagenUrl;

    // categoría del Salón; null = sin categoría
    @ManyToOne
    @JoinColumn(name = "categoria_id")
    private Categoria categoria;

    @Column(nullable = false)
    private boolean activa = true;

    @Column(nullable = false)
    private int orden = 0;

    @Column(name = "creada_en", nullable = false)
    private LocalDateTime creadaEn;

    // quién la editó por última vez y cuándo
    @ManyToOne
    @JoinColumn(name = "actualizado_por")
    private Colaborador actualizadoPor;

    @Column(name = "actualizado_en")
    private LocalDateTime actualizadoEn;
}
