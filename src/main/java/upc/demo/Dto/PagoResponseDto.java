package upc.demo.Dto;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Pago registrado con su distribución por prelación.
 */
@Data
@NoArgsConstructor
public class PagoResponseDto {

    private Integer idPago;
    private Integer idEstadoCuenta;
    private Integer idCliente;
    private String nombreCliente;
    private Integer idTienda;
    private LocalDateTime fechaPagoReal;
    private BigDecimal montoPagado;
    private String medioPago;
    private String comprobante;
    private Integer diasMora;
    private BigDecimal totalMora;
    private BigDecimal totalCompensatorio;
    private BigDecimal totalCapital;
    private String estadoCuenta;
    private List<PrelacionDto> prelacion = new ArrayList<>();
}
