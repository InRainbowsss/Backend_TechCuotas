package upc.demo.Dto;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * Generar el estado de cuenta de un cliente en una fecha de corte.
 */
@Data
@NoArgsConstructor
public class GenerarCorteRequestDto {

    private Integer idTienda;
    private Integer idCliente;
    private LocalDate fechaCorte;
}
