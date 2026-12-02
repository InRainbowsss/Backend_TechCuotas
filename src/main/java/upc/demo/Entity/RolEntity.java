package upc.demo.Entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Tabla rol. Catálogo de perfiles: ADMIN_SISTEMA, ADMIN_TIENDA y CLIENTE.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "rol", schema = "public")
public class RolEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_rol")
    private Integer idRol;

    @Column(name = "nombre")
    private String nombre;

    @Column(name = "descripcion")
    private String descripcion;
}
