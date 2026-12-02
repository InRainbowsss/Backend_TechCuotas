package upc.demo.Repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import upc.demo.Dto.CreditoDisponibleView;
import upc.demo.Entity.ClienteCreditoEntity;

import java.util.List;
import java.util.Optional;

@Repository
public interface ClienteCreditoRepository extends JpaRepository<ClienteCreditoEntity, Integer> {

    List<ClienteCreditoEntity> findByIdTiendaOrderByApellidosAscNombresAsc(Integer idTienda);

    Optional<ClienteCreditoEntity> findByIdClienteAndIdTienda(Integer idCliente, Integer idTienda);

    boolean existsByIdTiendaAndDni(Integer idTienda, String dni);

    List<ClienteCreditoEntity> findByIdUsuario(Integer idUsuario);

    long countByIdTiendaAndEstadoTrue(Integer idTienda);

    /** Crédito utilizado y disponible según la vista vw_credito_disponible. */
    @Query(value = """
            SELECT v.id_cliente AS idCliente, v.id_tienda AS idTienda, v.dni AS dni,
                   v.nombres AS nombres, v.apellidos AS apellidos, v.moneda AS moneda,
                   v.limite_credito AS limiteCredito, v.credito_utilizado AS creditoUtilizado,
                   v.credito_disponible AS creditoDisponible
            FROM public.vw_credito_disponible v
            WHERE v.id_cliente = :idCliente
            """, nativeQuery = true)
    Optional<CreditoDisponibleView> creditoDisponible(@Param("idCliente") Integer idCliente);

    @Query(value = """
            SELECT v.id_cliente AS idCliente, v.id_tienda AS idTienda, v.dni AS dni,
                   v.nombres AS nombres, v.apellidos AS apellidos, v.moneda AS moneda,
                   v.limite_credito AS limiteCredito, v.credito_utilizado AS creditoUtilizado,
                   v.credito_disponible AS creditoDisponible
            FROM public.vw_credito_disponible v
            WHERE v.id_tienda = :idTienda
            ORDER BY v.apellidos, v.nombres
            """, nativeQuery = true)
    List<CreditoDisponibleView> creditoDisponiblePorTienda(@Param("idTienda") Integer idTienda);
}
