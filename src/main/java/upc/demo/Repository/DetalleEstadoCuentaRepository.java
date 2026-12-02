package upc.demo.Repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import upc.demo.Entity.DetalleEstadoCuentaEntity;

import java.util.List;

@Repository
public interface DetalleEstadoCuentaRepository extends JpaRepository<DetalleEstadoCuentaEntity, Integer> {

    List<DetalleEstadoCuentaEntity> findByIdEstadoCuentaOrderByIdDetalleEstadoAsc(Integer idEstadoCuenta);
}
