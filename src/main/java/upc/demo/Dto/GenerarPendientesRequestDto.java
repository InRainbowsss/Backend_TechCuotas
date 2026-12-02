package upc.demo.Dto;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * Generar todos los cortes pendientes de una tienda hasta una fecha (por defecto, hoy).
 */
@Data
@NoArgsConstructor
public class GenerarPendientesRequestDto {

    private Integer idTienda;
    private LocalDate fechaReferencia;
}
