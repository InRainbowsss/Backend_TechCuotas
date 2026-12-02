package upc.demo.Entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Tabla estado_cuenta. Estado de cuenta generado en la fecha de corte de un cliente.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "estado_cuenta", schema = "public")
public class EstadoCuentaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_estado_cuenta")
    private Integer idEstadoCuenta;

    @Column(name = "id_cliente")
    private Integer idCliente;

    @Column(name = "id_tienda")
    private Integer idTienda;

    @Column(name = "fecha_corte")
    private LocalDate fechaCorte;

    @Column(name = "fecha_pago")
    private LocalDate fechaPago;

    @Column(name = "total_capital")
    private BigDecimal totalCapital;

    @Column(name = "total_interes_compensatorio")
    private BigDecimal totalInteresCompensatorio;

    @Column(name = "total_exigible")
    private BigDecimal totalExigible;

    @Column(name = "estado")
    private String estado = "PENDIENTE";

    @Column(name = "fecha_generacion", insertable = false, updatable = false)
    private LocalDateTime fechaGeneracion;
}
