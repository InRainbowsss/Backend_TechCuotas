package upc.demo.Dto;

import java.math.BigDecimal;

/**
 * Proyección de la vista vw_credito_disponible de la BD.
 */
public interface CreditoDisponibleView {

    Integer getIdCliente();

    Integer getIdTienda();

    String getDni();

    String getNombres();

    String getApellidos();

    String getMoneda();

    BigDecimal getLimiteCredito();

    BigDecimal getCreditoUtilizado();

    BigDecimal getCreditoDisponible();
}
