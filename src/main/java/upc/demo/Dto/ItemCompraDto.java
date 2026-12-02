package upc.demo.Dto;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Producto y cantidad de una compra.
 */
@Data
@NoArgsConstructor
public class ItemCompraDto {

    private Integer idProducto;
    private BigDecimal cantidad;
}
