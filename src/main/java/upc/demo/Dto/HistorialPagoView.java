package upc.demo.Dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Proyección de la vista vw_historial_pagos.
 */
public interface HistorialPagoView {

    Integer getIdPago();

    Integer getIdEstadoCuenta();

    Integer getIdCliente();

    Integer getIdTienda();

    String getDni();

    String getNombres();

    String getApellidos();

    LocalDateTime getFechaPagoReal();

    BigDecimal getMontoPagado();

    String getMedioPago();

    String getComprobante();

    BigDecimal getMontoMora();

    BigDecimal getMontoCompensatorio();

    BigDecimal getMontoCapital();

    LocalDate getFechaCorte();

    LocalDate getFechaPagoProgramada();

    String getEstadoCuenta();
}
