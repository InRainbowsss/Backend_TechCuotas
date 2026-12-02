package upc.demo.Dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Respuesta simple con un mensaje.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class MensajeDto {

    private String mensaje;
}
