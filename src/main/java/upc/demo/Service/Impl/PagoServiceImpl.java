package upc.demo.Service.Impl;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import upc.demo.Dto.HistorialPagoView;
import upc.demo.Dto.LiquidacionPagoDto;
import upc.demo.Dto.PagoRequestDto;
import upc.demo.Dto.PagoResponseDto;
import upc.demo.Dto.PrelacionDto;
import upc.demo.Entity.DetallePagoPrelacionEntity;
import upc.demo.Entity.EstadoCuentaEntity;
import upc.demo.Entity.PagoEntity;
import upc.demo.Entity.PlanPagoCuotaEntity;
import upc.demo.Exception.BusinessException;
import upc.demo.Exception.NotFoundException;
import upc.demo.Repository.ClienteCreditoRepository;
import upc.demo.Repository.DetallePagoPrelacionRepository;
import upc.demo.Repository.EstadoCuentaRepository;
import upc.demo.Repository.PagoRepository;
import upc.demo.Repository.PlanPagoCuotaRepository;
import upc.demo.Service.EstadoCuentaService;
import upc.demo.Service.PagoService;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
public class PagoServiceImpl implements PagoService {

    @Autowired
    private PagoRepository pagoRepository;

    @Autowired
    private DetallePagoPrelacionRepository prelacionRepository;

    @Autowired
    private EstadoCuentaRepository estadoRepository;

    @Autowired
    private PlanPagoCuotaRepository cuotaRepository;

    @Autowired
    private ClienteCreditoRepository clienteRepository;

    @Autowired
    private EstadoCuentaService estadoCuentaService;

    @PersistenceContext
    private EntityManager entityManager;

    @Value("${techcuotas.pagos.permitir-fecha-futura:true}")
    private boolean permitirFechaFutura;

    @Value("${techcuotas.pagos.max-dias-mora:365}")
    private long maxDiasMora;

    // =========================================================
    // 7.7 RegistrarPago: total exacto, sin pagos parciales,
    // distribuido por prelación (mora → compensatorio → capital)
    // =========================================================
    @Override
    @Transactional
    public PagoResponseDto registrar(PagoRequestDto r) {
        Integer idEstado = Validar.requerido(r.getIdEstadoCuenta(), "estado de cuenta");
        EstadoCuentaEntity ec = estadoRepository.findById(idEstado)
                .orElseThrow(() -> new NotFoundException("Estado de cuenta " + idEstado + " no encontrado."));
        if ("PAGADO".equals(ec.getEstado()) || pagoRepository.findByIdEstadoCuenta(idEstado).isPresent()) {
            throw new BusinessException("El estado de cuenta ya fue pagado.");
        }

        LocalDateTime fecha = r.getFechaPagoReal() == null ? LocalDateTime.now() : r.getFechaPagoReal();
        if (!permitirFechaFutura && fecha.isAfter(LocalDateTime.now().plusMinutes(5))) {
            throw new BusinessException("La fecha de pago no puede ser futura.");
        }
        if (fecha.toLocalDate().isBefore(ec.getFechaCorte())) {
            throw new BusinessException("La fecha de pago no puede ser anterior a la fecha de corte (" + ec.getFechaCorte() + ").");
        }
        long diasDespues = ChronoUnit.DAYS.between(ec.getFechaPago(), fecha.toLocalDate());
        if (maxDiasMora > 0 && diasDespues > maxDiasMora) {
            throw new BusinessException("La fecha de pago excede el máximo permitido de " + maxDiasMora
                    + " días después del vencimiento (" + ec.getFechaPago().plusDays(maxDiasMora) + ").");
        }
        BigDecimal monto = Validar.positivo(r.getMontoPagado(), "monto pagado").setScale(2, RoundingMode.HALF_UP);
        String medio = r.getMedioPago() == null ? "EFECTIVO" : Validar.catalogo(r.getMedioPago(), "medio de pago", Validar.MEDIOS_PAGO);

        // Total calculado por el backend y verificado con la función de la BD
        LiquidacionPagoDto liq = estadoCuentaService.liquidar(idEstado, fecha);
        BigDecimal totalBd = estadoRepository.totalExigiblePagoBd(idEstado, fecha);
        if (totalBd != null && liq.getTotalAPagar().compareTo(totalBd) != 0) {
            throw new BusinessException("Inconsistencia en el cálculo de mora (backend " + liq.getTotalAPagar()
                    + " vs BD " + totalBd + "). Revise las tasas moratorias.");
        }
        if (monto.compareTo(liq.getTotalAPagar()) != 0) {
            throw new BusinessException("Pago rechazado. No se admiten pagos parciales: el monto debe ser exactamente "
                    + liq.getTotalAPagar() + " (exigible " + liq.getTotalExigible() + " + mora " + liq.getInteresMoratorio() + ").");
        }

        PagoEntity pago = new PagoEntity();
        pago.setIdCliente(ec.getIdCliente());
        pago.setIdTienda(ec.getIdTienda());
        pago.setIdEstadoCuenta(idEstado);
        pago.setFechaPagoReal(fecha);
        pago.setMontoPagado(monto);
        pago.setMedioPago(medio);
        pago.setComprobante(Validar.opcional(r.getComprobante(), "comprobante", 50));
        pago = pagoRepository.save(pago);

        for (PrelacionDto p : liq.getPrelacion()) {
            DetallePagoPrelacionEntity d = new DetallePagoPrelacionEntity();
            d.setIdPago(pago.getIdPago());
            d.setIdCompra(p.getIdCompra());
            d.setIdCuota(p.getIdCuota());
            d.setMontoMora(p.getMontoMora());
            d.setMontoCompensatorio(p.getMontoCompensatorio());
            d.setMontoCapital(p.getMontoCapital());
            prelacionRepository.save(d);
        }

        // Los triggers de la BD marcan cuotas, compras y el estado de cuenta como pagados.
        entityManager.flush();
        entityManager.refresh(ec);
        return convertir(pago, ec.getEstado());
    }

    @Override
    @Transactional(readOnly = true)
    public PagoResponseDto obtener(Integer idPago) {
        PagoEntity pago = pagoRepository.findById(idPago)
                .orElseThrow(() -> new NotFoundException("Pago " + idPago + " no encontrado."));
        String estado = estadoRepository.findById(pago.getIdEstadoCuenta()).map(EstadoCuentaEntity::getEstado).orElse(null);
        return convertir(pago, estado);
    }

    @Override
    @Transactional(readOnly = true)
    public List<HistorialPagoView> historialTienda(Integer idTienda) {
        return pagoRepository.historialTienda(idTienda);
    }

    @Override
    @Transactional(readOnly = true)
    public List<HistorialPagoView> historialCliente(Integer idCliente) {
        return pagoRepository.historialCliente(idCliente);
    }

    private PagoResponseDto convertir(PagoEntity pago, String estadoCuenta) {
        PagoResponseDto dto = new PagoResponseDto();
        dto.setIdPago(pago.getIdPago());
        dto.setIdEstadoCuenta(pago.getIdEstadoCuenta());
        dto.setIdCliente(pago.getIdCliente());
        clienteRepository.findById(pago.getIdCliente())
                .ifPresent(c -> dto.setNombreCliente(c.getNombres() + " " + c.getApellidos()));
        dto.setIdTienda(pago.getIdTienda());
        dto.setFechaPagoReal(pago.getFechaPagoReal());
        dto.setMontoPagado(pago.getMontoPagado());
        dto.setMedioPago(pago.getMedioPago());
        dto.setComprobante(pago.getComprobante());
        dto.setEstadoCuenta(estadoCuenta);
        estadoRepository.findById(pago.getIdEstadoCuenta()).ifPresent(ec -> dto.setDiasMora(
                (int) Math.max(0, ChronoUnit.DAYS.between(ec.getFechaPago(), pago.getFechaPagoReal().toLocalDate()))));

        BigDecimal mora = BigDecimal.ZERO.setScale(2);
        BigDecimal comp = BigDecimal.ZERO.setScale(2);
        BigDecimal cap = BigDecimal.ZERO.setScale(2);
        for (DetallePagoPrelacionEntity d : prelacionRepository.findByIdPagoOrderByIdDetallePagoAsc(pago.getIdPago())) {
            Integer numero = d.getIdCuota() == null ? null
                    : cuotaRepository.findById(d.getIdCuota()).map(PlanPagoCuotaEntity::getNumeroCuota).orElse(null);
            dto.getPrelacion().add(new PrelacionDto(d.getIdCompra(), d.getIdCuota(), numero, d.getMontoMora(),
                    d.getMontoCompensatorio(), d.getMontoCapital(),
                    d.getMontoMora().add(d.getMontoCompensatorio()).add(d.getMontoCapital())));
            mora = mora.add(d.getMontoMora());
            comp = comp.add(d.getMontoCompensatorio());
            cap = cap.add(d.getMontoCapital());
        }
        dto.setTotalMora(mora);
        dto.setTotalCompensatorio(comp);
        dto.setTotalCapital(cap);
        return dto;
    }
}
