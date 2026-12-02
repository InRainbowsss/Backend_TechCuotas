package upc.demo.Repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import upc.demo.Dto.HistorialPagoView;
import upc.demo.Entity.PagoEntity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface PagoRepository extends JpaRepository<PagoEntity, Integer> {

    Optional<PagoEntity> findByIdEstadoCuenta(Integer idEstadoCuenta);

    String COLUMNAS_HISTORIAL = """
            SELECT v.id_pago AS idPago, v.id_estado_cuenta AS idEstadoCuenta, v.id_cliente AS idCliente,
                   v.id_tienda AS idTienda, v.dni AS dni, v.nombres AS nombres, v.apellidos AS apellidos,
                   v.fecha_pago_real AS fechaPagoReal, v.monto_pagado AS montoPagado, v.medio_pago AS medioPago,
                   v.comprobante AS comprobante, v.monto_mora AS montoMora,
                   v.monto_compensatorio AS montoCompensatorio, v.monto_capital AS montoCapital,
                   v.fecha_corte AS fechaCorte, v.fecha_pago_programada AS fechaPagoProgramada,
                   v.estado_cuenta AS estadoCuenta
            FROM public.vw_historial_pagos v
            """;

    @Query(value = COLUMNAS_HISTORIAL + " WHERE v.id_tienda = :idTienda ORDER BY v.fecha_pago_real DESC, v.id_pago DESC",
            nativeQuery = true)
    List<HistorialPagoView> historialTienda(@Param("idTienda") Integer idTienda);

    @Query(value = COLUMNAS_HISTORIAL + " WHERE v.id_cliente = :idCliente ORDER BY v.fecha_pago_real DESC, v.id_pago DESC",
            nativeQuery = true)
    List<HistorialPagoView> historialCliente(@Param("idCliente") Integer idCliente);

    @Query(value = """
            SELECT COALESCE(SUM(p.monto_pagado), 0) FROM public.pago p
            WHERE p.id_tienda = :idTienda AND p.fecha_pago_real >= :desde AND p.fecha_pago_real < :hasta
            """, nativeQuery = true)
    BigDecimal cobradoEntre(@Param("idTienda") Integer idTienda,
                            @Param("desde") LocalDateTime desde,
                            @Param("hasta") LocalDateTime hasta);
}
