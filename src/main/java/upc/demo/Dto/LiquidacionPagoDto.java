package upc.demo.Dto;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Cálculo del total a pagar en una fecha (vista previa del pago).
 */
@Data
@NoArgsConstructor
public class LiquidacionPagoDto {

    private Integer idEstadoCuenta;
    private LocalDate fechaPagoPactada;
    private LocalDateTime fechaPagoReal;
    private Integer diasMora;
    private BigDecimal totalExigible;
    private BigDecimal interesMoratorio;
    private BigDecimal totalAPagar;
    private List<PrelacionDto> prelacion = new ArrayList<>();
}
