package upc.demo.Dto;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Resultado completo del simulador, paso a paso.
 */
@Data
@NoArgsConstructor
public class CalculadoraResponseDto {

    private BigDecimal capital;
    private String moneda;
    private String modalidadPago;
    private Integer numeroCuotas;
    private LocalDate fechaCorte;
    private LocalDate fechaPago;
    private Integer diasGracia;
    private BigDecimal tasaGracia;
    private BigDecimal tem;
    private BigDecimal tea;
    private BigDecimal ted;
    private BigDecimal capitalCapitalizado;
    private BigDecimal cuotaFija;
    private BigDecimal interesCompensatorio;
    private BigDecimal totalExigible;
    private BigDecimal totalIntereses;
    private BigDecimal totalPagado;
    private BigDecimal tcea;
    private List<CuotaDto> cronograma = new ArrayList<>();
    private String baseMora;
    private LocalDate fechaVencimientoMora;
    private LocalDate fechaPagoReal;
    private Integer diasMora;
    private BigDecimal tasaMoraPeriodo;
    private BigDecimal interesMoratorio;
    private BigDecimal totalAPagarConMora;
    private List<PrelacionDto> prelacion = new ArrayList<>();
    private List<String> pasos = new ArrayList<>();
}
