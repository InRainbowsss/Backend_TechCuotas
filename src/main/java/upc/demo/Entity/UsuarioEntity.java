package upc.demo.Entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Tabla usuario. Cuenta de acceso a TechCuotas. La contraseña se guarda solo como hash.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "usuario", schema = "public")
public class UsuarioEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_usuario")
    private Integer idUsuario;

    @Column(name = "username")
    private String username;

    @Column(name = "password_hash")
    private String passwordHash;

    @Column(name = "email")
    private String email;

    @Column(name = "nombres_completos")
    private String nombresCompletos;

    @Column(name = "id_rol")
    private Integer idRol;

    @Column(name = "estado")
    private Boolean estado = true;

    @Column(name = "fecha_creacion", insertable = false, updatable = false)
    private LocalDateTime fechaCreacion;
}
