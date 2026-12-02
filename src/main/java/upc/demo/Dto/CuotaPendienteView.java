package upc.demo.Dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Proyección de las vistas vw_cuotas_pendientes y vw_cuotas_vencidas.
 */
public interface CuotaPendienteView {

    Integer getIdCuota();

    Integer getIdCompra();

    Integer getIdCliente();

    String getDni();

    String getNombres();

    String getApellidos();

    Integer getNumeroCuota();

    LocalDate getFechaVencimiento();

    BigDecimal getCuotaFija();

    BigDecimal getSaldoInsoluto();

    String getEstadoPago();

    Integer getDiasMora();
}
