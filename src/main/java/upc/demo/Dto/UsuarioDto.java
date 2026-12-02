package upc.demo.Dto;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Usuario del sistema. La contraseña solo se recibe al crear; nunca se devuelve.
 */
@Data
@NoArgsConstructor
public class UsuarioDto {

    private Integer idUsuario;
    private String username;
    private String password;
    private String email;
    private String nombresCompletos;
    private String rol;
    private Boolean estado;
    private LocalDateTime fechaCreacion;
}
