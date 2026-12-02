package upc.demo.Repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import upc.demo.Entity.EstadoCuentaEntity;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface EstadoCuentaRepository extends JpaRepository<EstadoCuentaEntity, Integer> {

    Optional<EstadoCuentaEntity> findByIdClienteAndFechaCorte(Integer idCliente, LocalDate fechaCorte);

    List<EstadoCuentaEntity> findByIdTiendaOrderByFechaCorteDescIdEstadoCuentaDesc(Integer idTienda);

    List<EstadoCuentaEntity> findByIdClienteOrderByFechaCorteDescIdEstadoCuentaDesc(Integer idCliente);

    List<EstadoCuentaEntity> findByIdTiendaAndEstadoInOrderByFechaPagoAsc(Integer idTienda, List<String> estados);

    long countByIdTiendaAndEstado(Integer idTienda, String estado);

    /** Ejecuta la función fn_actualizar_vencimientos() de la BD (marca cuotas, compras y estados vencidos). */
    @Query(value = "SELECT 1 FROM (SELECT public.fn_actualizar_vencimientos()) t", nativeQuery = true)
    Integer actualizarVencimientos();

    /** Total a pagar según la función fn_total_exigible_pago de la BD (incluye mora). */
    @Query(value = "SELECT public.fn_total_exigible_pago(:idEstadoCuenta, CAST(:fechaPago AS timestamp))", nativeQuery = true)
    java.math.BigDecimal totalExigiblePagoBd(@Param("idEstadoCuenta") Integer idEstadoCuenta,
                                            @Param("fechaPago") java.time.LocalDateTime fechaPago);
}
