package upc.demo.Dto;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Panel "Mi cuenta" del cliente.
 */
@Data
@NoArgsConstructor
public class ResumenClienteDto {

    private Integer idCliente;
    private String nombreCliente;
    private Integer idTienda;
    private String nombreTienda;
    private String moneda;
    private BigDecimal limiteCredito;
    private BigDecimal creditoUtilizado;
    private BigDecimal creditoDisponible;
    private Long comprasActivas;
    private LocalDate proximaFechaPago;
    private List<CuotaPendienteView> proximasCuotas = new ArrayList<>();
    private List<EstadoCuentaDto> estadosPorPagar = new ArrayList<>();
    private List<HistorialPagoView> ultimosPagos = new ArrayList<>();
}
