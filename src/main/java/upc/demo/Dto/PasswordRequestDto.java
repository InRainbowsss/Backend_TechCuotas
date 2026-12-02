package upc.demo.Dto;

import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Cambio de contraseña.
 */
@Data
@NoArgsConstructor
public class PasswordRequestDto {

    private String passwordNueva;
}
