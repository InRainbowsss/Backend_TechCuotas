package upc.demo.Dto;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * Cliente y condiciones de crédito. Si se envían username/password/email al crear, también se crea su cuenta CLIENTE.
 */
@Data
@NoArgsConstructor
public class ClienteCreditoDto {

    private Integer idCliente;
    private Integer idTienda;
    private Integer idUsuario;
    private String dni;
    private String nombres;
    private String apellidos;
    private String telefono;
    private String direccion;
    private String moneda;
    private BigDecimal limiteCredito;
    private String tipoTasa;
    private BigDecimal tasaInteres;
    private String periodoTasa;
    private String capitalizacionTasa;
    private String tipoTasaMora;
    private BigDecimal tasaMora;
    private String periodoTasaMora;
    private String capitalizacionMora;
    private Integer diaCorte;
    private LocalTime horaCorte;
    private Integer diaPago;
    private Integer plazoMaximoMeses;
    private Boolean estado;
    private LocalDateTime fechaRegistro;
    private BigDecimal creditoUtilizado;
    private BigDecimal creditoDisponible;
    private String username;
    private String password;
    private String email;
}
