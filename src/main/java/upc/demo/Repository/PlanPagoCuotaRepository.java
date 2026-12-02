package upc.demo.Repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import upc.demo.Dto.CuotaPendienteView;
import upc.demo.Entity.PlanPagoCuotaEntity;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface PlanPagoCuotaRepository extends JpaRepository<PlanPagoCuotaEntity, Integer> {

    List<PlanPagoCuotaEntity> findByIdCompraOrderByNumeroCuotaAsc(Integer idCompra);

    /** Cuotas que vencen en el ciclo (desde, hasta] y aún no figuran en un estado de cuenta. */
    @Query(value = """
            SELECT pc.* FROM public.plan_pago_cuota pc
            JOIN public.compra_credito cc ON cc.id_compra = pc.id_compra
            WHERE cc.id_cliente = :idCliente
              AND cc.id_tienda = :idTienda
              AND cc.estado <> 'ANULADA'
              AND pc.estado_pago <> 'PAGADA'
              AND pc.fecha_vencimiento > :desde
              AND pc.fecha_vencimiento <= :hasta
              AND NOT EXISTS (SELECT 1 FROM public.detalle_estado_cuenta d WHERE d.id_cuota = pc.id_cuota)
            ORDER BY cc.fecha_compra, pc.id_compra, pc.numero_cuota
            """, nativeQuery = true)
    List<PlanPagoCuotaEntity> cuotasPorFacturar(@Param("idCliente") Integer idCliente,
                                               @Param("idTienda") Integer idTienda,
                                               @Param("desde") LocalDate desde,
                                               @Param("hasta") LocalDate hasta);

    /** Fechas (texto ISO yyyy-MM-dd) de vencimiento con cuotas aún sin estado de cuenta (hasta una fecha dada). */
    @Query(value = """
            SELECT DISTINCT CAST(pc.fecha_vencimiento AS varchar) FROM public.plan_pago_cuota pc
            JOIN public.compra_credito cc ON cc.id_compra = pc.id_compra
            WHERE cc.id_cliente = :idCliente
              AND cc.estado <> 'ANULADA'
              AND pc.estado_pago <> 'PAGADA'
              AND pc.fecha_vencimiento <= :hasta
              AND NOT EXISTS (SELECT 1 FROM public.detalle_estado_cuenta d WHERE d.id_cuota = pc.id_cuota)
            """, nativeQuery = true)
    List<String> vencimientosPendientes(@Param("idCliente") Integer idCliente,
                                           @Param("hasta") LocalDate hasta);

    @Query(value = """
            SELECT v.id_cuota AS idCuota, v.id_compra AS idCompra, v.id_cliente AS idCliente,
                   v.dni AS dni, v.nombres AS nombres, v.apellidos AS apellidos,
                   v.numero_cuota AS numeroCuota, v.fecha_vencimiento AS fechaVencimiento,
                   v.cuota_fija AS cuotaFija, v.saldo_insoluto AS saldoInsoluto,
                   v.estado_pago AS estadoPago, 0 AS diasMora
            FROM public.vw_cuotas_pendientes v
            WHERE v.id_tienda = :idTienda
            ORDER BY v.fecha_vencimiento, v.id_cuota
            LIMIT 20
            """, nativeQuery = true)
    List<CuotaPendienteView> proximasCuotasTienda(@Param("idTienda") Integer idTienda);

    @Query(value = """
            SELECT v.id_cuota AS idCuota, v.id_compra AS idCompra, v.id_cliente AS idCliente,
                   v.dni AS dni, v.nombres AS nombres, v.apellidos AS apellidos,
                   v.numero_cuota AS numeroCuota, v.fecha_vencimiento AS fechaVencimiento,
                   v.cuota_fija AS cuotaFija, v.saldo_insoluto AS saldoInsoluto,
                   v.estado_pago AS estadoPago, v.dias_mora AS diasMora
            FROM public.vw_cuotas_vencidas v
            WHERE v.id_tienda = :idTienda
            ORDER BY v.fecha_vencimiento, v.id_cuota
            """, nativeQuery = true)
    List<CuotaPendienteView> cuotasVencidasTienda(@Param("idTienda") Integer idTienda);

    @Query(value = """
            SELECT v.id_cuota AS idCuota, v.id_compra AS idCompra, v.id_cliente AS idCliente,
                   v.dni AS dni, v.nombres AS nombres, v.apellidos AS apellidos,
                   v.numero_cuota AS numeroCuota, v.fecha_vencimiento AS fechaVencimiento,
                   v.cuota_fija AS cuotaFija, v.saldo_insoluto AS saldoInsoluto,
                   v.estado_pago AS estadoPago, 0 AS diasMora
            FROM public.vw_cuotas_pendientes v
            WHERE v.id_cliente = :idCliente
            ORDER BY v.fecha_vencimiento, v.id_cuota
            """, nativeQuery = true)
    List<CuotaPendienteView> proximasCuotasCliente(@Param("idCliente") Integer idCliente);
}
