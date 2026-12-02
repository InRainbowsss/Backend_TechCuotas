package upc.demo.Service.Impl;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import upc.demo.Dto.CalculadoraRequestDto;
import upc.demo.Dto.CalculadoraResponseDto;
import upc.demo.Dto.CicloDto;
import upc.demo.Dto.ConversionTasaRequestDto;
import upc.demo.Dto.ConversionTasaResponseDto;
import upc.demo.Dto.CuotaDto;
import upc.demo.Dto.PrelacionDto;
import upc.demo.Exception.BusinessException;
import upc.demo.Service.CalculadoraService;
import upc.demo.Service.CalculoFinancieroService;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

@Service
public class CalculadoraServiceImpl implements CalculadoraService {

    @Autowired
    private CalculoFinancieroService calculo;

    @Override
    public CalculadoraResponseDto simular(CalculadoraRequestDto r) {
        // ---------- Validación de datos de entrada ----------
        BigDecimal capital = Validar.positivo(r.getCapital(), "capital").setScale(2, RoundingMode.HALF_UP);
        String tipo = Validar.catalogo(r.getTipoTasa(), "tipo de tasa", Validar.TIPOS_TASA);
        BigDecimal tasa = Validar.positivo(r.getTasa(), "tasa");
        String periodo = Validar.catalogo(r.getPeriodoTasa(), "periodo de la tasa", Validar.PERIODOS);
        String cap = "NOMINAL".equals(tipo)
                ? Validar.catalogo(r.getCapitalizacionTasa(), "capitalización", Validar.PERIODOS) : null;
        int diaCorte = Validar.rango(r.getDiaCorte(), "día de corte", 1, 28);
        int diaPago = Validar.rango(r.getDiaPago(), "día de pago", 1, 28);
        String modalidad = r.getModalidadPago() == null ? "CUOTAS" : r.getModalidadPago().trim().toUpperCase();
        if (!modalidad.equals("CUOTAS") && !modalidad.equals("FIN_DE_MES")) {
            throw new BusinessException("La modalidad debe ser FIN_DE_MES o CUOTAS.");
        }
        int n = modalidad.equals("FIN_DE_MES") ? 1 : Validar.rango(r.getNumeroCuotas(), "número de cuotas", 2, 360);
        LocalDateTime fechaCompra = r.getFechaCompra() == null ? LocalDateTime.now() : r.getFechaCompra();
        LocalTime horaCorte = r.getHoraCorte() == null ? LocalTime.of(23, 59, 59) : r.getHoraCorte();
        String moneda = r.getMoneda() == null ? "PEN" : r.getMoneda().toUpperCase();
        String simbolo = "USD".equals(moneda) ? "US$ " : "S/ ";

        CalculadoraResponseDto res = new CalculadoraResponseDto();
        List<String> pasos = res.getPasos();
        res.setCapital(capital);
        res.setMoneda(moneda);
        res.setModalidadPago(modalidad);
        res.setNumeroCuotas(n);

        // ---------- Paso 1: ciclo de la compra ----------
        CicloDto ciclo = calculo.calcularCiclo(fechaCompra, diaCorte, horaCorte, diaPago);
        res.setFechaCorte(ciclo.getFechaCorte());
        res.setFechaPago(ciclo.getFechaPago());
        res.setDiasGracia(ciclo.getDiasGracia());
        pasos.add("Ciclo: la compra del " + fechaCompra.toLocalDate() + " pertenece al corte del " + ciclo.getFechaCorte()
                + "; la fecha de pago es el " + ciclo.getFechaPago() + " (" + ciclo.getDiasGracia() + " días).");

        // ---------- Paso 2: tasas equivalentes ----------
        BigDecimal tem = calculo.tasaEfectiva(tipo, tasa, periodo, cap, CalculoFinancieroService.DIAS_MES);
        res.setTem(tem);
        res.setTea(calculo.tasaEfectiva(tipo, tasa, periodo, cap, CalculoFinancieroService.DIAS_ANIO));
        res.setTed(calculo.tasaEfectiva(tipo, tasa, periodo, cap, 1));
        if ("NOMINAL".equals(tipo)) {
            pasos.add("Tasa nominal " + periodo + " " + porcentaje(tasa) + " capitalizable " + cap
                    + ": iC = TN × dC/dP; TEM = (1 + iC)^(30/dC) − 1 = " + porcentaje(tem) + ".");
        } else {
            pasos.add("Tasa efectiva " + periodo + " " + porcentaje(tasa) + ": TEM = (1 + i)^(30/"
                    + calculo.diasPeriodo(periodo) + ") − 1 = " + porcentaje(tem) + ".");
        }

        List<BigDecimal> flujos = new ArrayList<>();
        List<Integer> dias = new ArrayList<>();
        BigDecimal baseMora;
        BigDecimal compensatorioBase;
        BigDecimal capitalBase;
        LocalDate vencimientoMora;

        if (modalidad.equals("FIN_DE_MES")) {
            // ---------- Pago único a fin de mes ----------
            BigDecimal iD = calculo.tasaEfectiva(tipo, tasa, periodo, cap, ciclo.getDiasGracia());
            BigDecimal interes = calculo.interes(capital, iD);
            BigDecimal total = capital.add(interes);
            res.setTasaGracia(iD);
            res.setInteresCompensatorio(interes);
            res.setTotalExigible(total);
            res.setTotalIntereses(interes);
            res.setTotalPagado(total);
            res.getCronograma().add(new CuotaDto(null, 1, ciclo.getFechaPago(), capital, interes, capital, total,
                    BigDecimal.ZERO.setScale(2), "PENDIENTE"));
            pasos.add("Tasa para " + ciclo.getDiasGracia() + " días = " + porcentaje(iD) + "; interés compensatorio = "
                    + simbolo + capital + " × " + iD + " = " + simbolo + interes + ".");
            pasos.add("Total exigible en la fecha de pago = " + simbolo + capital + " + " + simbolo + interes + " = " + simbolo + total + ".");
            flujos.add(total);
            dias.add(ciclo.getDiasGracia());
            baseMora = total;
            compensatorioBase = interes;
            capitalBase = capital;
            vencimientoMora = ciclo.getFechaPago();
        } else {
            // ---------- Cuotas: gracia total + método francés ----------
            BigDecimal iG = calculo.tasaEfectiva(tipo, tasa, periodo, cap, ciclo.getDiasGracia());
            BigDecimal capitalCap = calculo.capitalizar(capital, iG);
            List<CuotaDto> cronograma = calculo.generarCronograma(capitalCap, tem, n, ciclo.getFechaPago());
            BigDecimal cuota = cronograma.get(0).getCuotaFija();
            BigDecimal totalPagado = BigDecimal.ZERO;
            for (int k = 0; k < cronograma.size(); k++) {
                totalPagado = totalPagado.add(cronograma.get(k).getCuotaFija());
                flujos.add(cronograma.get(k).getCuotaFija());
                dias.add(ciclo.getDiasGracia() + CalculoFinancieroService.DIAS_MES * (k + 1));
            }
            res.setTasaGracia(iG);
            res.setCapitalCapitalizado(capitalCap);
            res.setCuotaFija(cuota);
            res.setCronograma(cronograma);
            res.setTotalPagado(totalPagado);
            res.setTotalIntereses(totalPagado.subtract(capital));
            pasos.add("Gracia total de " + ciclo.getDiasGracia() + " días: iG = " + porcentaje(iG) + "; S = "
                    + simbolo + capital + " × (1 + iG) = " + simbolo + capitalCap + ".");
            pasos.add("Cuota francesa: R = S · TEM / (1 − (1 + TEM)^−" + n + ") = " + simbolo + cuota
                    + ". La última cuota ajusta el redondeo para dejar saldo 0.00.");
            pasos.add("Total pagado en " + n + " cuotas = " + simbolo + totalPagado + "; intereses = " + simbolo
                    + totalPagado.subtract(capital) + ".");
            CuotaDto primera = cronograma.get(0);
            baseMora = primera.getCuotaFija();
            compensatorioBase = primera.getInteres();
            capitalBase = primera.getAmortizacion();
            vencimientoMora = primera.getFechaVencimiento();
        }

        // ---------- TCEA ----------
        res.setTcea(calculo.tcea(capital, flujos, dias));
        pasos.add("TCEA = (1 + TIR diaria)^360 − 1 = " + porcentaje(res.getTcea())
                + " (sin comisiones ni seguros, coincide con la TEA salvo redondeos).");

        // ---------- Mora (opcional) ----------
        if (r.getFechaPagoReal() != null && r.getTasaMora() != null && r.getTasaMora().signum() > 0) {
            String tipoMora = r.getTipoTasaMora() == null ? "EFECTIVA"
                    : Validar.catalogo(r.getTipoTasaMora(), "tipo de tasa moratoria", Validar.TIPOS_TASA);
            String periodoMora = r.getPeriodoTasaMora() == null ? "ANUAL"
                    : Validar.catalogo(r.getPeriodoTasaMora(), "periodo de la tasa moratoria", Validar.PERIODOS);
            String capMora = "NOMINAL".equals(tipoMora)
                    ? Validar.catalogo(r.getCapitalizacionMora(), "capitalización de la mora", Validar.PERIODOS) : null;

            int diasMora = (int) Math.max(0, ChronoUnit.DAYS.between(vencimientoMora, r.getFechaPagoReal().toLocalDate()));
            BigDecimal iMora = calculo.tasaEfectiva(tipoMora, r.getTasaMora(), periodoMora, capMora, diasMora);
            BigDecimal mora = calculo.interes(baseMora, iMora);

            res.setBaseMora(modalidad.equals("FIN_DE_MES") ? "Total exigible del pago a fin de mes" : "Primera cuota del cronograma");
            res.setFechaVencimientoMora(vencimientoMora);
            res.setFechaPagoReal(r.getFechaPagoReal().toLocalDate());
            res.setDiasMora(diasMora);
            res.setTasaMoraPeriodo(iMora);
            res.setInteresMoratorio(mora);
            res.setTotalAPagarConMora(baseMora.add(mora));
            res.getPrelacion().add(new PrelacionDto(null, null, modalidad.equals("CUOTAS") ? 1 : null,
                    mora, compensatorioBase, capitalBase, mora.add(compensatorioBase).add(capitalBase)));
            pasos.add("Mora: " + diasMora + " días de atraso; tasa moratoria equivalente = " + porcentaje(iMora)
                    + "; interés moratorio = " + simbolo + baseMora + " × " + iMora + " = " + simbolo + mora
                    + ". Total a pagar = " + simbolo + baseMora.add(mora) + ".");
            pasos.add("Prelación del pago: 1.° mora " + simbolo + mora + ", 2.° interés compensatorio " + simbolo
                    + compensatorioBase + ", 3.° capital " + simbolo + capitalBase + ".");
        }
        return res;
    }

    @Override
    public ConversionTasaResponseDto convertirTasa(ConversionTasaRequestDto r) {
        String tipo = Validar.catalogo(r.getTipoTasa(), "tipo de tasa", Validar.TIPOS_TASA);
        BigDecimal tasa = Validar.positivo(r.getTasa(), "tasa");
        String periodo = Validar.catalogo(r.getPeriodoTasa(), "periodo de la tasa", Validar.PERIODOS);
        String cap = "NOMINAL".equals(tipo)
                ? Validar.catalogo(r.getCapitalizacionTasa(), "capitalización", Validar.PERIODOS) : null;
        int dias = Validar.rango(r.getDiasObjetivo(), "días objetivo", 0, 36000);

        ConversionTasaResponseDto res = new ConversionTasaResponseDto();
        res.setDiasObjetivo(dias);
        res.setTasaEquivalente(calculo.tasaEfectiva(tipo, tasa, periodo, cap, dias));
        res.setTem(calculo.tasaEfectiva(tipo, tasa, periodo, cap, 30));
        res.setTea(calculo.tasaEfectiva(tipo, tasa, periodo, cap, 360));
        res.setTed(calculo.tasaEfectiva(tipo, tasa, periodo, cap, 1));
        return res;
    }

    private String porcentaje(BigDecimal tasa) {
        return tasa.multiply(BigDecimal.valueOf(100)).setScale(7, RoundingMode.HALF_UP).toPlainString() + " %";
    }
}
