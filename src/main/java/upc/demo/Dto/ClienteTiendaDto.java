package upc.demo.Dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Relación crediticia de un usuario CLIENTE con una tienda.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ClienteTiendaDto {

    private Integer idCliente;
    private Integer idTienda;
    private String nombreTienda;
}
