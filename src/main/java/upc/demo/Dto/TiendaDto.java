package upc.demo.Dto;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Datos de la tienda (pantalla Gestión de tiendas).
 */
@Data
@NoArgsConstructor
public class TiendaDto {

    private Integer idTienda;
    private String ruc;
    private String razonSocial;
    private String nombreComercial;
    private String giroNegocio;
    private String direccion;
    private String telefono;
    private Integer idUsuarioAdmin;
    private String nombreAdmin;
    private Boolean estado;
    private LocalDateTime fechaRegistro;
}
