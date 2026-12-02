package upc.demo.Dto;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Tasa efectiva equivalente.
 */
@Data
@NoArgsConstructor
public class ConversionTasaResponseDto {

    private Integer diasObjetivo;
    private BigDecimal tasaEquivalente;
    private BigDecimal tem;
    private BigDecimal tea;
    private BigDecimal ted;
}
