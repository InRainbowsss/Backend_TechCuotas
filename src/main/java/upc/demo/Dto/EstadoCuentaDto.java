package upc.demo.Dto;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Estado de cuenta con su detalle y, si venció, la mora y el total actualizado.
 */
@Data
@NoArgsConstructor
public class EstadoCuentaDto {

    private Integer idEstadoCuenta;
    private Integer idCliente;
    private String nombreCliente;
    private String dniCliente;
    private Integer idTienda;
    private String nombreTienda;
    private String moneda;
    private LocalDate fechaCorte;
    private LocalDate fechaPago;
    private BigDecimal totalCapital;
    private BigDecimal totalInteresCompensatorio;
    private BigDecimal totalExigible;
    private String estado;
    private LocalDateTime fechaGeneracion;
    private LocalDate fechaConsulta;
    private Integer diasMora;
    private BigDecimal interesMoratorio;
    private BigDecimal totalAPagar;
    private Integer idPago;
    private List<LineaEstadoCuentaDto> lineas = new ArrayList<>();
}
