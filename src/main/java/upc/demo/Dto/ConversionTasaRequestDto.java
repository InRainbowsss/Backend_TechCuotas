package upc.demo.Dto;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Conversión de una tasa a otro plazo (herramienta del simulador).
 */
@Data
@NoArgsConstructor
public class ConversionTasaRequestDto {

    private String tipoTasa;
    private BigDecimal tasa;
    private String periodoTasa;
    private String capitalizacionTasa;
    private Integer diasObjetivo;
}
