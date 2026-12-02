package upc.demo.Service;

import upc.demo.Dto.CicloDto;
import upc.demo.Dto.CuotaDto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/**
 * Motor financiero de TechCuotas. Implementa las rutinas del capítulo 7 del informe:
 * conversión de tasas, ciclo de la compra, cronograma francés, mora y TCEA.
 * Convenciones: año de 360 días, mes de 30 días, importes con 2 decimales y tasas con 9.
 */
public interface CalculoFinancieroService {

    int DIAS_ANIO = 360;
    int DIAS_MES = 30;
    int DEC_DINERO = 2;
    int DEC_TASA = 9;

    /** DiasPeriodo(p): ANUAL 360, SEMESTRAL 180, TRIMESTRAL 90, BIMESTRAL 60, MENSUAL 30, QUINCENAL 15, DIARIA 1. */
    int diasPeriodo(String periodo);

    /** TasaEfectiva(tasa, tipo, periodo, capitalizacion, n): tasa efectiva equivalente de n días (9 decimales). */
    BigDecimal tasaEfectiva(String tipo, BigDecimal tasa, String periodo, String capitalizacion, int dias);

    /** CalcularFechaPago(fechaCorte, diaCorte, diaPago). */
    LocalDate calcularFechaPago(LocalDate fechaCorte, int diaCorte, int diaPago);

    /** CalcularCiclo(fechaHoraCompra, diaCorte, horaCorte, diaPago). */
    CicloDto calcularCiclo(LocalDateTime fechaHoraCompra, int diaCorte, LocalTime horaCorte, int diaPago);

    /** Capital capitalizado durante la gracia total: S = C · (1 + iG). */
    BigDecimal capitalizar(BigDecimal capital, BigDecimal tasaGracia);

    /** Cuota fija: R = P · i / (1 − (1 + i)^−n). */
    BigDecimal cuotaFrancesa(BigDecimal capital, BigDecimal tem, int numeroCuotas);

    /** GenerarCronograma: la última cuota absorbe el ajuste de redondeo y deja saldo 0.00. */
    List<CuotaDto> generarCronograma(BigDecimal capital, BigDecimal tem, int numeroCuotas, LocalDate fechaPago);

    /** Interés de un monto por una tasa ya convertida: round(monto · i, 2). */
    BigDecimal interes(BigDecimal monto, BigDecimal tasa);

    /** TCEA a partir de los flujos: −capital en t0 y cada pago en su día (base 360). */
    BigDecimal tcea(BigDecimal capitalRecibido, List<BigDecimal> pagos, List<Integer> diasDesdeInicio);

    /** Redondeo monetario (2 decimales, HALF_UP). */
    BigDecimal redondearDinero(BigDecimal valor);
}
