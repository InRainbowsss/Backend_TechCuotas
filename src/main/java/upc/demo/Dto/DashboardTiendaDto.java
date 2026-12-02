package upc.demo.Dto;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Indicadores del panel principal de la tienda.
 */
@Data
@NoArgsConstructor
public class DashboardTiendaDto {

    private Integer idTienda;
    private String nombreTienda;
    private LocalDate fecha;
    private BigDecimal ventasMes;
    private BigDecimal cobradoMes;
    private Long clientesActivos;
    private BigDecimal lineaOtorgada;
    private BigDecimal creditoUtilizado;
    private Long comprasVigentes;
    private Long comprasVencidas;
    private Long comprasPagadas;
    private Long estadosPendientes;
    private Long estadosVencidos;
    private Long estadosPagados;
    private List<CuotaPendienteView> proximasCuotas = new ArrayList<>();
    private List<CuotaPendienteView> cuotasVencidas = new ArrayList<>();
    private List<EstadoCuentaDto> estadosPorCobrar = new ArrayList<>();
}
