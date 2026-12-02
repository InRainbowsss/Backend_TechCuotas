package upc.demo.Entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * Tabla detalle_pago_prelacion. Distribución del pago según la prelación: 1.° mora, 2.° interés compensatorio, 3.° capital.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "detalle_pago_prelacion", schema = "public")
public class DetallePagoPrelacionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_detalle_pago")
    private Integer idDetallePago;

    @Column(name = "id_pago")
    private Integer idPago;

    @Column(name = "id_compra")
    private Integer idCompra;

    @Column(name = "id_cuota")
    private Integer idCuota;

    @Column(name = "monto_mora")
    private BigDecimal montoMora;

    @Column(name = "monto_compensatorio")
    private BigDecimal montoCompensatorio;

    @Column(name = "monto_capital")
    private BigDecimal montoCapital;
}
