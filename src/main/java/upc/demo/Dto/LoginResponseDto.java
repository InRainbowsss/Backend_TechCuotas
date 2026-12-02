package upc.demo.Dto;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * Datos del usuario autenticado. El frontend los guarda para mostrar el menú según el rol.
 */
@Data
@NoArgsConstructor
public class LoginResponseDto {

    private Integer idUsuario;
    private String username;
    private String nombresCompletos;
    private String email;
    private String rol;
    private Integer idTienda;
    private String nombreTienda;
    private String token;
    private List<ClienteTiendaDto> clientes = new ArrayList<>();
}
