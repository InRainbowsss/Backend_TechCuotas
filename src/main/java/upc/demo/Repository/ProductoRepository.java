package upc.demo.Repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import upc.demo.Entity.ProductoEntity;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProductoRepository extends JpaRepository<ProductoEntity, Integer> {

    List<ProductoEntity> findByIdTiendaOrderByNombreAsc(Integer idTienda);

    Optional<ProductoEntity> findByIdProductoAndIdTienda(Integer idProducto, Integer idTienda);

    boolean existsByIdTiendaAndCodigo(Integer idTienda, String codigo);
}
