package upc.demo.Dto;

import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Credenciales del inicio de sesión.
 */
@Data
@NoArgsConstructor
public class LoginRequestDto {

    private String username;
    private String password;
}
