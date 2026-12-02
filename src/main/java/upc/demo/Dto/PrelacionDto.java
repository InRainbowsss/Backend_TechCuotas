package upc.demo.Dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Imputación de un pago a una línea: 1.° mora, 2.° interés compensatorio, 3.° capital.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PrelacionDto {

    private Integer idCompra;
    private Integer idCuota;
    private Integer numeroCuota;
    private BigDecimal montoMora;
    private BigDecimal montoCompensatorio;
    private BigDecimal montoCapital;
    private BigDecimal total;
}
