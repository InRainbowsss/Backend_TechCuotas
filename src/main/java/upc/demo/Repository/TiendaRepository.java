package upc.demo.Repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import upc.demo.Entity.TiendaEntity;

import java.util.List;

@Repository
public interface TiendaRepository extends JpaRepository<TiendaEntity, Integer> {

    boolean existsByRuc(String ruc);

    List<TiendaEntity> findByIdUsuarioAdmin(Integer idUsuarioAdmin);

    List<TiendaEntity> findAllByOrderByIdTiendaAsc();
}
