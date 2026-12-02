package upc.demo.Service.Impl;

import org.springframework.stereotype.Service;
import upc.demo.Dto.CicloDto;
import upc.demo.Dto.CuotaDto;
import upc.demo.Exception.BusinessException;
import upc.demo.Service.CalculoFinancieroService;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

@Service
public class CalculoFinancieroServiceImpl implements CalculoFinancieroService {

    /** Precisión interna de los cálculos (muy superior a los 9 decimales exigidos). */
    private static final MathContext MC = new MathContext(50, RoundingMode.HALF_EVEN);
    private static final BigDecimal DOS = BigDecimal.valueOf(2);

    // =========================================================
    // 7.1 Notación: DiasPeriodo(p)
    // =========================================================
    @Override
    public int diasPeriodo(String periodo) {
        if (periodo == null) {
            throw new BusinessException("Periodo financiero no indicado.");
        }
        return switch (periodo.trim().toUpperCase()) {
            case "ANUAL" -> 360;
            case "SEMESTRAL" -> 180;
            case "TRIMESTRAL" -> 90;
            case "BIMESTRAL" -> 60;
            case "MENSUAL" -> 30;
            case "QUINCENAL" -> 15;
            case "DIARIA" -> 1;
            default -> throw new BusinessException("Periodo financiero no válido: " + periodo);
        };
    }

    // =========================================================
    // 7.2 Conversión de tasas: TasaEfectiva(tasa, n)
    // (misma lógica que la función fn_tasa_efectiva de la BD)
    // =========================================================
    @Override
    public BigDecimal tasaEfectiva(String tipo, BigDecimal tasa, String periodo, String capitalizacion, int dias) {
        if (dias < 0) {
            throw new BusinessException("Los días objetivo no pueden ser negativos.");
        }
        if (tasa == null || tasa.signum() < 0) {
            throw new BusinessException("La tasa no puede ser negativa.");
        }
        if (dias == 0 || tasa.signum() == 0) {
            return BigDecimal.ZERO.setScale(DEC_TASA);
        }

        BigDecimal dP = BigDecimal.valueOf(diasPeriodo(periodo));
        BigDecimal resultado;

        if ("EFECTIVA".equalsIgnoreCase(tipo)) {
            // i = (1 + tasa)^(n / dP) − 1
            BigDecimal exponente = BigDecimal.valueOf(dias).divide(dP, MC);
            resultado = potencia(BigDecimal.ONE.add(tasa), exponente).subtract(BigDecimal.ONE);

        } else if ("NOMINAL".equalsIgnoreCase(tipo)) {
            if (capitalizacion == null || capitalizacion.isBlank()) {
                throw new BusinessException("Una tasa NOMINAL requiere periodo de capitalización.");
            }
            BigDecimal dC = BigDecimal.valueOf(diasPeriodo(capitalizacion));
            // iC = tasa × (dC / dP) ;  i = (1 + iC)^(n / dC) − 1
            BigDecimal iC = tasa.multiply(dC).divide(dP, MC);
            BigDecimal exponente = BigDecimal.valueOf(dias).divide(dC, MC);
            resultado = potencia(BigDecimal.ONE.add(iC), exponente).subtract(BigDecimal.ONE);

        } else {
            throw new BusinessException("Tipo de tasa no válido: " + tipo);
        }

        return resultado.setScale(DEC_TASA, RoundingMode.HALF_UP);
    }

    // =========================================================
    // 7.3 Ciclo de la compra
    // =========================================================
    @Override
    public LocalDate calcularFechaPago(LocalDate fechaCorte, int diaCorte, int diaPago) {
        LocalDate pagoMismoMes = LocalDate.of(fechaCorte.getYear(), fechaCorte.getMonth(), diaPago);
        return diaPago > diaCorte ? pagoMismoMes : pagoMismoMes.plusMonths(1);
    }

    @Override
    public CicloDto calcularCiclo(LocalDateTime fechaHoraCompra, int diaCorte, LocalTime horaCorte, int diaPago) {
        LocalTime hora = horaCorte != null ? horaCorte : LocalTime.of(23, 59, 59);
        LocalDateTime corteMes = LocalDateTime.of(
                LocalDate.of(fechaHoraCompra.getYear(), fechaHoraCompra.getMonth(), diaCorte), hora);

        LocalDate fechaCorte = !fechaHoraCompra.isAfter(corteMes)
                ? corteMes.toLocalDate()
                : corteMes.toLocalDate().plusMonths(1);      // pasa al ciclo siguiente

        LocalDate fechaPago = calcularFechaPago(fechaCorte, diaCorte, diaPago);
        int diasGracia = (int) ChronoUnit.DAYS.between(fechaHoraCompra.toLocalDate(), fechaPago);

        return new CicloDto(fechaCorte, fechaPago, diasGracia);
    }

    // =========================================================
    // 7.4 / 7.5 Capitalización y cronograma francés
    // =========================================================
    @Override
    public BigDecimal capitalizar(BigDecimal capital, BigDecimal tasaGracia) {
        return redondearDinero(capital.multiply(BigDecimal.ONE.add(tasaGracia)));
    }

    @Override
    public BigDecimal cuotaFrancesa(BigDecimal capital, BigDecimal tem, int numeroCuotas) {
        if (numeroCuotas < 1) {
            throw new BusinessException("El número de cuotas debe ser mayor o igual a 1.");
        }
        if (tem.signum() == 0) {
            return redondearDinero(capital.divide(BigDecimal.valueOf(numeroCuotas), MC));
        }
        // R = P · i / (1 − (1 + i)^−n)
        BigDecimal factor = BigDecimal.ONE.add(tem).pow(numeroCuotas, MC);
        BigDecimal descuento = BigDecimal.ONE.subtract(BigDecimal.ONE.divide(factor, MC));
        return redondearDinero(capital.multiply(tem).divide(descuento, MC));
    }

    @Override
    public List<CuotaDto> generarCronograma(BigDecimal capital, BigDecimal tem, int numeroCuotas, LocalDate fechaPago) {
        BigDecimal cuota = cuotaFrancesa(capital, tem, numeroCuotas);
        List<CuotaDto> cronograma = new ArrayList<>();
        BigDecimal saldo = redondearDinero(capital);

        for (int k = 1; k <= numeroCuotas; k++) {
            BigDecimal interes = interes(saldo, tem);
            BigDecimal amortizacion;
            BigDecimal cuotaK;

            if (k < numeroCuotas) {
                amortizacion = cuota.subtract(interes);
                cuotaK = cuota;
            } else {                       // última cuota: ajuste de redondeo
                amortizacion = saldo;
                cuotaK = saldo.add(interes);
            }
            BigDecimal saldoFinal = saldo.subtract(amortizacion);

            cronograma.add(new CuotaDto(null, k, fechaPago.plusMonths(k), saldo, interes,
                    amortizacion, cuotaK, saldoFinal, "PENDIENTE"));
            saldo = saldoFinal;
        }
        return cronograma;
    }

    @Override
    public BigDecimal interes(BigDecimal monto, BigDecimal tasa) {
        return redondearDinero(monto.multiply(tasa));
    }

    // =========================================================
    // TCEA = (1 + TIR diaria)^360 − 1, con TIR por bisección
    // =========================================================
    @Override
    public BigDecimal tcea(BigDecimal capitalRecibido, List<BigDecimal> pagos, List<Integer> diasDesdeInicio) {
        double capital = capitalRecibido.doubleValue();
        double bajo = 0.0;
        double alto = 0.05;               // 5 % diario es una cota holgada
        if (valorPresente(pagos, diasDesdeInicio, 0.0) <= capital) {
            return BigDecimal.ZERO.setScale(7);
        }
        for (int i = 0; i < 300; i++) {
            double medio = (bajo + alto) / 2;
            if (valorPresente(pagos, diasDesdeInicio, medio) > capital) {
                bajo = medio;
            } else {
                alto = medio;
            }
        }
        double tirDiaria = (bajo + alto) / 2;
        double tcea = Math.pow(1 + tirDiaria, DIAS_ANIO) - 1;
        return BigDecimal.valueOf(tcea).setScale(7, RoundingMode.HALF_UP);
    }

    private double valorPresente(List<BigDecimal> pagos, List<Integer> dias, double tasaDiaria) {
        double vp = 0;
        for (int i = 0; i < pagos.size(); i++) {
            vp += pagos.get(i).doubleValue() / Math.pow(1 + tasaDiaria, dias.get(i));
        }
        return vp;
    }

    @Override
    public BigDecimal redondearDinero(BigDecimal valor) {
        return valor.setScale(DEC_DINERO, RoundingMode.HALF_UP);
    }

    // =========================================================
    // Potencia con exponente decimal en alta precisión: b^e = exp(e · ln b)
    // (BigDecimal no la trae; se evita usar double para no perder precisión)
    // =========================================================
    private BigDecimal potencia(BigDecimal base, BigDecimal exponente) {
        if (base.signum() <= 0) {
            throw new BusinessException("Base no válida para la potencia: " + base);
        }
        return exp(exponente.multiply(ln(base), MC));
    }

    /** ln(x) = 2 · atanh((x − 1) / (x + 1)), con reducción x = m · 2^k. */
    private BigDecimal ln(BigDecimal x) {
        int k = 0;
        while (x.compareTo(DOS) > 0) {
            x = x.divide(DOS, MC);
            k++;
        }
        while (x.compareTo(BigDecimal.ONE) < 0) {
            x = x.multiply(DOS, MC);
            k--;
        }
        BigDecimal z = x.subtract(BigDecimal.ONE).divide(x.add(BigDecimal.ONE), MC);
        BigDecimal z2 = z.multiply(z, MC);
        BigDecimal termino = z;
        BigDecimal suma = z;
        BigDecimal limite = BigDecimal.ONE.movePointLeft(48);
        for (int n = 3; n < 2000; n += 2) {
            termino = termino.multiply(z2, MC);
            BigDecimal t = termino.divide(BigDecimal.valueOf(n), MC);
            suma = suma.add(t, MC);
            if (t.abs().compareTo(limite) < 0) {
                break;
            }
        }
        BigDecimal resultado = suma.multiply(DOS, MC);
        if (k != 0) {
            resultado = resultado.add(ln2().multiply(BigDecimal.valueOf(k), MC), MC);
        }
        return resultado;
    }

    private static BigDecimal LN2;

    private BigDecimal ln2() {
        if (LN2 == null) {
            // ln 2 = 2 · atanh(1/3)
            BigDecimal z = BigDecimal.ONE.divide(BigDecimal.valueOf(3), MC);
            BigDecimal z2 = z.multiply(z, MC);
            BigDecimal termino = z;
            BigDecimal suma = z;
            for (int n = 3; n < 400; n += 2) {
                termino = termino.multiply(z2, MC);
                suma = suma.add(termino.divide(BigDecimal.valueOf(n), MC), MC);
            }
            LN2 = suma.multiply(DOS, MC);
        }
        return LN2;
    }

    /** exp(x) por serie de Taylor con reducción del argumento. */
    private BigDecimal exp(BigDecimal x) {
        int mitades = 0;
        while (x.abs().compareTo(new BigDecimal("0.5")) > 0) {
            x = x.divide(DOS, MC);
            mitades++;
        }
        BigDecimal suma = BigDecimal.ONE;
        BigDecimal termino = BigDecimal.ONE;
        BigDecimal limite = BigDecimal.ONE.movePointLeft(48);
        for (int n = 1; n < 500; n++) {
            termino = termino.multiply(x, MC).divide(BigDecimal.valueOf(n), MC);
            suma = suma.add(termino, MC);
            if (termino.abs().compareTo(limite) < 0) {
                break;
            }
        }
        for (int i = 0; i < mitades; i++) {
            suma = suma.multiply(suma, MC);
        }
        return suma;
    }
}
