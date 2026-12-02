package upc.demo.Entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Tabla plan_pago_cuota. Cuota del cronograma francés de una compra en cuotas.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "plan_pago_cuota", schema = "public")
public class PlanPagoCuotaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_cuota")
    private Integer idCuota;

    @Column(name = "id_compra")
    private Integer idCompra;

    @Column(name = "numero_cuota")
    private Integer numeroCuota;

    @Column(name = "fecha_vencimiento")
    private LocalDate fechaVencimiento;

    @Column(name = "saldo_inicial")
    private BigDecimal saldoInicial;

    @Column(name = "cuota_fija")
    private BigDecimal cuotaFija;

    @Column(name = "interes")
    private BigDecimal interes;

    @Column(name = "amortizacion")
    private BigDecimal amortizacion;

    @Column(name = "saldo_insoluto")
    private BigDecimal saldoInsoluto;

    @Column(name = "estado_pago")
    private String estadoPago = "PENDIENTE";
}
