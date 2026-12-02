package upc.demo.Dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Una fila del cronograma de pagos (método francés vencido simple ordinario).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CuotaDto {

    private Integer idCuota;
    private Integer numeroCuota;
    private LocalDate fechaVencimiento;
    private BigDecimal saldoInicial;
    private BigDecimal interes;
    private BigDecimal amortizacion;
    private BigDecimal cuotaFija;
    private BigDecimal saldoInsoluto;
    private String estadoPago;
}
