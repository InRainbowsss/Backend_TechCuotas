package upc.demo.Entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * Tabla detalle_estado_cuenta. Línea del estado de cuenta: una compra a fin de mes o una cuota que vence.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "detalle_estado_cuenta", schema = "public")
public class DetalleEstadoCuentaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_detalle_estado")
    private Integer idDetalleEstado;

    @Column(name = "id_estado_cuenta")
    private Integer idEstadoCuenta;

    @Column(name = "id_compra")
    private Integer idCompra;

    @Column(name = "id_cuota")
    private Integer idCuota;

    @Column(name = "capital_exigible")
    private BigDecimal capitalExigible;

    @Column(name = "interes_compensatorio")
    private BigDecimal interesCompensatorio;

    @Column(name = "total_linea")
    private BigDecimal totalLinea;
}
