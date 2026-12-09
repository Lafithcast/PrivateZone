package PrivateZone.PrivateZone.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.io.Serializable;
import lombok.Data;

// producto que recomienda cada barista (HU-17): uno por barista, por eso el id es el del colaborador
@Data
@Entity
@Table(name = "recomendacion")
public class Recomendacion implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @Column(name = "colaborador_id")
    private Long colaboradorId;

    @OneToOne(optional = false)
    @JoinColumn(name = "colaborador_id", insertable = false, updatable = false)
    private Colaborador colaborador;

    @ManyToOne(optional = false)
    @JoinColumn(name = "producto_id")
    private Producto producto;
}
