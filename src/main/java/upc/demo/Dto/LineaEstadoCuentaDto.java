package upc.demo.Dto;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Línea del estado de cuenta, con la mora a la fecha de consulta.
 */
@Data
@NoArgsConstructor
public class LineaEstadoCuentaDto {

    private Integer idDetalleEstado;
    private Integer idCompra;
    private Integer idCuota;
    private Integer numeroCuota;
    private Integer totalCuotas;
    private String modalidadPago;
    private LocalDateTime fechaCompra;
    private String descripcion;
    private BigDecimal capitalExigible;
    private BigDecimal interesCompensatorio;
    private BigDecimal totalLinea;
    private BigDecimal interesMoratorio;
}
