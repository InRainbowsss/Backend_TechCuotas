package upc.demo.Dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * Resultado de la rutina CalcularCiclo (informe, punto 7.3):
 * fecha de corte aplicable, fecha de pago correspondiente y días de gracia.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CicloDto {

    private LocalDate fechaCorte;
    private LocalDate fechaPago;
    private Integer diasGracia;
}
