package PrivateZone.PrivateZone.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

// pedido para llevar del Café (HU-19): se paga al retirar en caja o por SINPE Móvil
@Data
@Entity
@Table(name = "pedido")
public class Pedido implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String PAGO_CAJA = "CAJA";
    public static final String PAGO_SINPE = "SINPE";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 80)
    private String nombre;

    @Column(nullable = false, length = 20)
    private String telefono;

    // día del retiro (siempre el mismo día en que se hace el pedido)
    @Column(nullable = false)
    private LocalDate fecha;

    @Column(name = "hora_retiro", nullable = false)
    private LocalTime horaRetiro;

    @Column(name = "metodo_pago", nullable = false, length = 10)
    private String metodoPago;

    // total en colones, calculado en el servidor con los precios del momento
    @Column(nullable = false)
    private Integer total;

    @Column(nullable = false, length = 20)
    private String estado = "PENDIENTE";

    @Column(name = "creado_en", nullable = false)
    private LocalDateTime creadoEn;

    @OneToMany(mappedBy = "pedido", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private List<PedidoDetalle> detalles = new ArrayList<>();

    public void agregarDetalle(Producto producto, int cantidad) {
        PedidoDetalle d = new PedidoDetalle();
        d.setPedido(this);
        d.setProducto(producto);
        d.setCantidad(cantidad);
        d.setPrecioUnitario(producto.getPrecio());
        detalles.add(d);
    }

    public int getCantidadArticulos() {
        return detalles.stream().mapToInt(PedidoDetalle::getCantidad).sum();
    }
}
