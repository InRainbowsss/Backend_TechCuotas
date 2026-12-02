package upc.demo.Dto;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * Datos del simulador del método francés (no guarda nada en la BD). Las tasas van en tanto por uno: 24 % = 0.24.
 */
@Data
@NoArgsConstructor
public class CalculadoraRequestDto {

    private BigDecimal capital;
    private String moneda;
    private String tipoTasa;
    private BigDecimal tasa;
    private String periodoTasa;
    private String capitalizacionTasa;
    private LocalDateTime fechaCompra;
    private Integer diaCorte;
    private LocalTime horaCorte;
    private Integer diaPago;
    private String modalidadPago;
    private Integer numeroCuotas;
    private String tipoTasaMora;
    private BigDecimal tasaMora;
    private String periodoTasaMora;
    private String capitalizacionMora;
    private LocalDateTime fechaPagoReal;
}
