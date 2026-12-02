package upc.demo.Repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import upc.demo.Entity.DetallePagoPrelacionEntity;

import java.util.List;

@Repository
public interface DetallePagoPrelacionRepository extends JpaRepository<DetallePagoPrelacionEntity, Integer> {

    List<DetallePagoPrelacionEntity> findByIdPagoOrderByIdDetallePagoAsc(Integer idPago);
}
