package upc.demo.Dto;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Registro del pago total de un estado de cuenta.
 */
@Data
@NoArgsConstructor
public class PagoRequestDto {

    private Integer idEstadoCuenta;
    private LocalDateTime fechaPagoReal;
    private BigDecimal montoPagado;
    private String medioPago;
    private String comprobante;
}
