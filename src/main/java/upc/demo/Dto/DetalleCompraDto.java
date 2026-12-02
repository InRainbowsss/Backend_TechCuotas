package upc.demo.Dto;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Línea de la compra.
 */
@Data
@NoArgsConstructor
public class DetalleCompraDto {

    private Integer idDetalle;
    private Integer idProducto;
    private String codigo;
    private String nombreProducto;
    private BigDecimal cantidad;
    private BigDecimal precioUnitario;
    private BigDecimal subtotal;
}
