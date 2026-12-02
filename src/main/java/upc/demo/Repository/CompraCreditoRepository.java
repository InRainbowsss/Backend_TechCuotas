package upc.demo.Repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import upc.demo.Entity.CompraCreditoEntity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface CompraCreditoRepository extends JpaRepository<CompraCreditoEntity, Integer> {

    List<CompraCreditoEntity> findByIdTiendaOrderByFechaCompraDescIdCompraDesc(Integer idTienda);

    List<CompraCreditoEntity> findByIdClienteOrderByFechaCompraDescIdCompraDesc(Integer idCliente);

    /** Compras a fin de mes de un ciclo que todavía no figuran en un estado de cuenta (rutina GenerarCorte). */
    @Query(value = """
            SELECT cc.* FROM public.compra_credito cc
            WHERE cc.id_cliente = :idCliente
              AND cc.id_tienda = :idTienda
              AND cc.modalidad_pago = 'FIN_DE_MES'
              AND cc.fecha_corte_aplicable = :fechaCorte
              AND cc.estado IN ('VIGENTE', 'VENCIDA')
              AND NOT EXISTS (SELECT 1 FROM public.detalle_estado_cuenta d
                              WHERE d.id_compra = cc.id_compra AND d.id_cuota IS NULL)
            ORDER BY cc.fecha_compra, cc.id_compra
            """, nativeQuery = true)
    List<CompraCreditoEntity> finDeMesPorFacturar(@Param("idCliente") Integer idCliente,
                                                 @Param("idTienda") Integer idTienda,
                                                 @Param("fechaCorte") LocalDate fechaCorte);

    /** Fechas (texto ISO yyyy-MM-dd) de corte con compras a fin de mes aún sin estado de cuenta (hasta una fecha dada). */
    @Query(value = """
            SELECT DISTINCT CAST(cc.fecha_corte_aplicable AS varchar) FROM public.compra_credito cc
            WHERE cc.id_cliente = :idCliente
              AND cc.modalidad_pago = 'FIN_DE_MES'
              AND cc.fecha_corte_aplicable <= :hasta
              AND cc.estado IN ('VIGENTE', 'VENCIDA')
              AND NOT EXISTS (SELECT 1 FROM public.detalle_estado_cuenta d
                              WHERE d.id_compra = cc.id_compra AND d.id_cuota IS NULL)
            """, nativeQuery = true)
    List<String> cortesFinDeMesPendientes(@Param("idCliente") Integer idCliente,
                                             @Param("hasta") LocalDate hasta);

    @Query(value = """
            SELECT COALESCE(SUM(cc.monto_total), 0) FROM public.compra_credito cc
            WHERE cc.id_tienda = :idTienda AND cc.estado <> 'ANULADA'
              AND cc.fecha_compra >= :desde AND cc.fecha_compra < :hasta
            """, nativeQuery = true)
    BigDecimal ventasEntre(@Param("idTienda") Integer idTienda,
                           @Param("desde") LocalDateTime desde,
                           @Param("hasta") LocalDateTime hasta);

    long countByIdTiendaAndEstado(Integer idTienda, String estado);

    long countByIdClienteAndEstadoIn(Integer idCliente, List<String> estados);
}
