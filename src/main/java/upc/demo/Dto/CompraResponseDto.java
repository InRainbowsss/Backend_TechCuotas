package upc.demo.Dto;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Compra con su ciclo, capitalización, cronograma y TCEA. Si idCompra es null es solo una previsualización.
 */
@Data
@NoArgsConstructor
public class CompraResponseDto {

    private Integer idCompra;
    private Integer idCliente;
    private String nombreCliente;
    private Integer idTienda;
    private LocalDateTime fechaCompra;
    private String modalidadPago;
    private Integer numeroCuotas;
    private BigDecimal montoTotal;
    private LocalDate fechaCorteAplicable;
    private LocalDate fechaPagoCorrespondiente;
    private Integer diasGracia;
    private BigDecimal tasaGracia;
    private BigDecimal capitalCapitalizado;
    private String moneda;
    private String tipoTasa;
    private BigDecimal tasa;
    private String periodoTasa;
    private String capitalizacionTasa;
    private BigDecimal tem;
    private BigDecimal cuotaFija;
    private BigDecimal interesCompensatorio;
    private BigDecimal totalIntereses;
    private BigDecimal totalAPagar;
    private BigDecimal tcea;
    private String estado;
    private BigDecimal creditoDisponible;
    private List<DetalleCompraDto> detalles = new ArrayList<>();
    private List<CuotaDto> cronograma = new ArrayList<>();
}
