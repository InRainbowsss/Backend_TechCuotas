package upc.demo.Dto;

import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Activar o desactivar un registro.
 */
@Data
@NoArgsConstructor
public class EstadoRequestDto {

    private Boolean estado;
}
