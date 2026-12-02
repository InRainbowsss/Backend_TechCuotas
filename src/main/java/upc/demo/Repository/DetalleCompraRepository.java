package upc.demo.Repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import upc.demo.Entity.DetalleCompraEntity;

import java.util.List;

@Repository
public interface DetalleCompraRepository extends JpaRepository<DetalleCompraEntity, Integer> {

    List<DetalleCompraEntity> findByIdCompraOrderByIdDetalleAsc(Integer idCompra);
}
