package upc.demo.Service.Impl;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import upc.demo.Dto.EstadoCuentaDto;
import upc.demo.Dto.GenerarCorteRequestDto;
import upc.demo.Dto.GenerarPendientesRequestDto;
import upc.demo.Dto.LineaEstadoCuentaDto;
import upc.demo.Dto.LiquidacionPagoDto;
import upc.demo.Dto.PrelacionDto;
import upc.demo.Entity.ClienteCreditoEntity;
import upc.demo.Entity.CompraCreditoEntity;
import upc.demo.Entity.DetalleEstadoCuentaEntity;
import upc.demo.Entity.DetallePagoPrelacionEntity;
import upc.demo.Entity.EstadoCuentaEntity;
import upc.demo.Entity.PagoEntity;
import upc.demo.Entity.PlanPagoCuotaEntity;
import upc.demo.Entity.TiendaEntity;
import upc.demo.Exception.BusinessException;
import upc.demo.Exception.NotFoundException;
import upc.demo.Repository.ClienteCreditoRepository;
import upc.demo.Repository.CompraCreditoRepository;
import upc.demo.Repository.DetalleEstadoCuentaRepository;
import upc.demo.Repository.DetallePagoPrelacionRepository;
import upc.demo.Repository.EstadoCuentaRepository;
import upc.demo.Repository.PagoRepository;
import upc.demo.Repository.PlanPagoCuotaRepository;
import upc.demo.Repository.TiendaRepository;
import upc.demo.Service.CalculoFinancieroService;
import upc.demo.Service.EstadoCuentaService;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

@Service
public class EstadoCuentaServiceImpl implements EstadoCuentaService {

    @Autowired
    private EstadoCuentaRepository estadoRepository;

    @Autowired
    private DetalleEstadoCuentaRepository detalleRepository;

    @Autowired
    private CompraCreditoRepository compraRepository;

    @Autowired
    private PlanPagoCuotaRepository cuotaRepository;

    @Autowired
    private ClienteCreditoRepository clienteRepository;

    @Autowired
    private TiendaRepository tiendaRepository;

    @Autowired
    private PagoRepository pagoRepository;

    @Autowired
    private DetallePagoPrelacionRepository prelacionRepository;

    @Autowired
    private CalculoFinancieroService calculo;

    @Value("${techcuotas.pagos.max-dias-mora:365}")
    private long maxDiasMora;

    // =========================================================
    // 7.6 GenerarCorte
    // =========================================================
    @Override
    @Transactional
    public EstadoCuentaDto generarCorte(GenerarCorteRequestDto r) {
        Integer idTienda = Validar.requerido(r.getIdTienda(), "tienda");
        Integer idCliente = Validar.requerido(r.getIdCliente(), "cliente");
        LocalDate fechaCorte = Validar.requerido(r.getFechaCorte(), "fecha de corte");

        ClienteCreditoEntity cliente = clienteRepository.findByIdClienteAndIdTienda(idCliente, idTienda)
                .orElseThrow(() -> new BusinessException("El cliente no pertenece a la tienda."));

        // Idempotente: si ya existe el estado de cuenta de ese corte, se devuelve el mismo.
        EstadoCuentaEntity existente = estadoRepository.findByIdClienteAndFechaCorte(idCliente, fechaCorte).orElse(null);
        if (existente != null) {
            return obtener(existente.getIdEstadoCuenta(), null);
        }

        LocalDate fechaPago = calculo.calcularFechaPago(fechaCorte, cliente.getDiaCorte(), cliente.getDiaPago());

        // 1. Compras a fin de mes del ciclo, ordenadas por fecha
        List<CompraCreditoEntity> finDeMes = compraRepository.finDeMesPorFacturar(idCliente, idTienda, fechaCorte);
        // 2. Cuotas que vencen en esta fecha de pago
        List<PlanPagoCuotaEntity> cuotas = cuotaRepository.cuotasPorFacturar(idCliente, idTienda,
                fechaPago.minusMonths(1), fechaPago);

        if (finDeMes.isEmpty() && cuotas.isEmpty()) {
            TreeSet<LocalDate> pendientes = new TreeSet<>();
            LocalDate horizonte = LocalDate.now().plusYears(5);
            for (String f : compraRepository.cortesFinDeMesPendientes(idCliente, horizonte)) {
                pendientes.add(LocalDate.parse(f));
            }
            for (String f : cuotaRepository.vencimientosPendientes(idCliente, horizonte)) {
                pendientes.add(cortePara(LocalDate.parse(f), cliente));
            }
            if (pendientes.isEmpty()) {
                throw new BusinessException("No hay compras ni cuotas por facturar para el corte del " + fechaCorte
                        + ". Este cliente no tiene obligaciones pendientes de facturar.");
            }
            String sugerencias = pendientes.stream().limit(4).map(LocalDate::toString)
                    .reduce((a, b) -> a + ", " + b).orElse("");
            throw new BusinessException("No hay compras ni cuotas por facturar para el corte del " + fechaCorte
                    + ". Cortes pendientes disponibles para este cliente: " + sugerencias + ".");
        }

        List<DetalleEstadoCuentaEntity> lineas = new ArrayList<>();
        BigDecimal totalCapital = BigDecimal.ZERO;
        BigDecimal totalInteres = BigDecimal.ZERO;

        for (CompraCreditoEntity c : finDeMes) {
            int d = (int) ChronoUnit.DAYS.between(c.getFechaCompra().toLocalDate(), fechaPago);
            BigDecimal iD = calculo.tasaEfectiva(c.getTipoTasaAplicada(), c.getTasaAplicada(),
                    c.getPeriodoTasaAplicada(), c.getCapitalizacionTasaAplicada(), Math.max(d, 0));
            BigDecimal interes = calculo.interes(c.getMontoTotal(), iD);
            lineas.add(linea(c.getIdCompra(), null, c.getMontoTotal(), interes));
            totalCapital = totalCapital.add(c.getMontoTotal());
            totalInteres = totalInteres.add(interes);
        }
        for (PlanPagoCuotaEntity q : cuotas) {
            lineas.add(linea(q.getIdCompra(), q.getIdCuota(), q.getAmortizacion(), q.getInteres()));
            totalCapital = totalCapital.add(q.getAmortizacion());
            totalInteres = totalInteres.add(q.getInteres());
        }

        EstadoCuentaEntity ec = new EstadoCuentaEntity();
        ec.setIdCliente(idCliente);
        ec.setIdTienda(idTienda);
        ec.setFechaCorte(fechaCorte);
        ec.setFechaPago(fechaPago);
        ec.setTotalCapital(totalCapital);
        ec.setTotalInteresCompensatorio(totalInteres);
        ec.setTotalExigible(totalCapital.add(totalInteres));
        ec.setEstado(fechaPago.isBefore(LocalDate.now()) ? "VENCIDO" : "PENDIENTE");
        ec = estadoRepository.save(ec);

        for (DetalleEstadoCuentaEntity l : lineas) {
            l.setIdEstadoCuenta(ec.getIdEstadoCuenta());
            detalleRepository.save(l);
        }
        estadoRepository.flush();
        return obtener(ec.getIdEstadoCuenta(), null);
    }

    @Override
    @Transactional
    public List<EstadoCuentaDto> generarPendientes(GenerarPendientesRequestDto r) {
        Integer idTienda = Validar.requerido(r.getIdTienda(), "tienda");
        LocalDate referencia = r.getFechaReferencia() == null ? LocalDate.now() : r.getFechaReferencia();
        List<EstadoCuentaDto> generados = new ArrayList<>();

        for (ClienteCreditoEntity cliente : clienteRepository.findByIdTiendaOrderByApellidosAscNombresAsc(idTienda)) {
            TreeSet<LocalDate> cortes = new TreeSet<>();
            for (String f : compraRepository.cortesFinDeMesPendientes(cliente.getIdCliente(), referencia)) {
                cortes.add(LocalDate.parse(f));
            }
            for (String f : cuotaRepository.vencimientosPendientes(cliente.getIdCliente(), referencia.plusMonths(2))) {
                LocalDate corte = cortePara(LocalDate.parse(f), cliente);
                if (!corte.isAfter(referencia)) {
                    cortes.add(corte);
                }
            }
            for (LocalDate corte : cortes) {
                if (estadoRepository.findByIdClienteAndFechaCorte(cliente.getIdCliente(), corte).isPresent()) {
                    continue;
                }
                GenerarCorteRequestDto req = new GenerarCorteRequestDto();
                req.setIdTienda(idTienda);
                req.setIdCliente(cliente.getIdCliente());
                req.setFechaCorte(corte);
                try {
                    generados.add(generarCorte(req));
                } catch (BusinessException sinLineas) {
                    // no había nada que facturar en ese corte
                }
            }
        }
        return generados;
    }

    /** Fecha de corte cuya fecha de pago corresponde al vencimiento indicado. */
    private LocalDate cortePara(LocalDate vencimiento, ClienteCreditoEntity c) {
        LocalDate corte = LocalDate.of(vencimiento.getYear(), vencimiento.getMonth(), c.getDiaCorte());
        return c.getDiaPago() > c.getDiaCorte() ? corte : corte.minusMonths(1);
    }

    @Override
    @Transactional(readOnly = true)
    public List<EstadoCuentaDto> listarPorTienda(Integer idTienda) {
        List<EstadoCuentaDto> lista = new ArrayList<>();
        for (EstadoCuentaEntity ec : estadoRepository.findByIdTiendaOrderByFechaCorteDescIdEstadoCuentaDesc(idTienda)) {
            EstadoCuentaDto dto = obtener(ec.getIdEstadoCuenta(), null);
            dto.setLineas(new ArrayList<>());
            lista.add(dto);
        }
        return lista;
    }

    @Override
    @Transactional(readOnly = true)
    public List<EstadoCuentaDto> listarPorCliente(Integer idCliente) {
        List<EstadoCuentaDto> lista = new ArrayList<>();
        for (EstadoCuentaEntity ec : estadoRepository.findByIdClienteOrderByFechaCorteDescIdEstadoCuentaDesc(idCliente)) {
            EstadoCuentaDto dto = obtener(ec.getIdEstadoCuenta(), null);
            dto.setLineas(new ArrayList<>());
            lista.add(dto);
        }
        return lista;
    }

    // =========================================================
    // Detalle del estado de cuenta con la mora a la fecha de consulta
    // =========================================================
    @Override
    @Transactional(readOnly = true)
    public EstadoCuentaDto obtener(Integer idEstadoCuenta, LocalDate fechaConsulta) {
        EstadoCuentaEntity ec = buscar(idEstadoCuenta);
        LocalDate consulta = fechaConsulta == null ? LocalDate.now() : fechaConsulta;

        EstadoCuentaDto dto = new EstadoCuentaDto();
        dto.setIdEstadoCuenta(ec.getIdEstadoCuenta());
        dto.setIdCliente(ec.getIdCliente());
        dto.setIdTienda(ec.getIdTienda());
        dto.setFechaCorte(ec.getFechaCorte());
        dto.setFechaPago(ec.getFechaPago());
        dto.setTotalCapital(ec.getTotalCapital());
        dto.setTotalInteresCompensatorio(ec.getTotalInteresCompensatorio());
        dto.setTotalExigible(ec.getTotalExigible());
        dto.setEstado(ec.getEstado());
        dto.setFechaGeneracion(ec.getFechaGeneracion());
        clienteRepository.findById(ec.getIdCliente()).ifPresent(c -> {
            dto.setNombreCliente(c.getNombres() + " " + c.getApellidos());
            dto.setDniCliente(c.getDni());
            dto.setMoneda(c.getMoneda());
        });
        tiendaRepository.findById(ec.getIdTienda()).map(TiendaEntity::getNombreComercial).ifPresent(dto::setNombreTienda);

        PagoEntity pago = pagoRepository.findByIdEstadoCuenta(ec.getIdEstadoCuenta()).orElse(null);

        if (pago != null) {
            // Ya pagado: se muestra la mora realmente cobrada.
            dto.setIdPago(pago.getIdPago());
            dto.setFechaConsulta(pago.getFechaPagoReal().toLocalDate());
            dto.setDiasMora((int) Math.max(0, ChronoUnit.DAYS.between(ec.getFechaPago(), pago.getFechaPagoReal().toLocalDate())));
            BigDecimal mora = BigDecimal.ZERO.setScale(2);
            for (DetallePagoPrelacionEntity d : prelacionRepository.findByIdPagoOrderByIdDetallePagoAsc(pago.getIdPago())) {
                mora = mora.add(d.getMontoMora());
            }
            dto.setInteresMoratorio(mora);
            dto.setTotalAPagar(pago.getMontoPagado());
            dto.setLineas(lineas(ec, pago.getFechaPagoReal().toLocalDate()));
        } else {
            List<LineaEstadoCuentaDto> lineas = lineas(ec, consulta);
            BigDecimal mora = BigDecimal.ZERO.setScale(2);
            for (LineaEstadoCuentaDto l : lineas) {
                mora = mora.add(l.getInteresMoratorio());
            }
            dto.setFechaConsulta(consulta);
            dto.setDiasMora((int) Math.max(0, ChronoUnit.DAYS.between(ec.getFechaPago(), consulta)));
            dto.setInteresMoratorio(mora);
            dto.setTotalAPagar(ec.getTotalExigible().add(mora));
            dto.setLineas(lineas);
        }
        return dto;
    }

    // =========================================================
    // Liquidación: total exacto a pagar en una fecha + prelación
    // =========================================================
    @Override
    @Transactional(readOnly = true)
    public LiquidacionPagoDto liquidar(Integer idEstadoCuenta, LocalDateTime fechaPagoReal) {
        EstadoCuentaEntity ec = buscar(idEstadoCuenta);
        if (pagoRepository.findByIdEstadoCuenta(idEstadoCuenta).isPresent() || "PAGADO".equals(ec.getEstado())) {
            throw new BusinessException("El estado de cuenta ya fue pagado.");
        }
        LocalDateTime fecha = fechaPagoReal == null ? LocalDateTime.now() : fechaPagoReal;
        if (fecha.toLocalDate().isBefore(ec.getFechaCorte())) {
            throw new BusinessException("La fecha de pago no puede ser anterior a la fecha de corte (" + ec.getFechaCorte() + ").");
        }
        long diasDespues = ChronoUnit.DAYS.between(ec.getFechaPago(), fecha.toLocalDate());
        if (maxDiasMora > 0 && diasDespues > maxDiasMora) {
            throw new BusinessException("La fecha de pago excede el máximo permitido de " + maxDiasMora
                    + " días después del vencimiento (" + ec.getFechaPago().plusDays(maxDiasMora) + ").");
        }

        LiquidacionPagoDto dto = new LiquidacionPagoDto();
        dto.setIdEstadoCuenta(idEstadoCuenta);
        dto.setFechaPagoPactada(ec.getFechaPago());
        dto.setFechaPagoReal(fecha);
        dto.setDiasMora((int) Math.max(0, ChronoUnit.DAYS.between(ec.getFechaPago(), fecha.toLocalDate())));
        dto.setTotalExigible(ec.getTotalExigible());

        BigDecimal moraTotal = BigDecimal.ZERO.setScale(2);
        for (LineaEstadoCuentaDto l : lineas(ec, fecha.toLocalDate())) {
            moraTotal = moraTotal.add(l.getInteresMoratorio());
            // Prelación (Código Civil, art. 1257): 1.° mora, 2.° interés compensatorio, 3.° capital
            dto.getPrelacion().add(new PrelacionDto(l.getIdCompra(), l.getIdCuota(), l.getNumeroCuota(),
                    l.getInteresMoratorio(), l.getInteresCompensatorio(), l.getCapitalExigible(),
                    l.getInteresMoratorio().add(l.getTotalLinea())));
        }
        dto.setInteresMoratorio(moraTotal);
        dto.setTotalAPagar(ec.getTotalExigible().add(moraTotal));
        return dto;
    }

    @Override
    @Transactional
    public void actualizarVencimientos() {
        estadoRepository.actualizarVencimientos();
    }

    // ---------------------------------------------------------
    // Auxiliares
    // ---------------------------------------------------------

    /**
     * Líneas del estado de cuenta con su interés moratorio a una fecha.
     * La mora se calcula línea por línea sobre el total de la línea, igual que fn_total_exigible_pago.
     */
    private List<LineaEstadoCuentaDto> lineas(EstadoCuentaEntity ec, LocalDate fecha) {
        int diasMora = (int) Math.max(0, ChronoUnit.DAYS.between(ec.getFechaPago(), fecha));
        List<LineaEstadoCuentaDto> lista = new ArrayList<>();

        for (DetalleEstadoCuentaEntity d : detalleRepository.findByIdEstadoCuentaOrderByIdDetalleEstadoAsc(ec.getIdEstadoCuenta())) {
            CompraCreditoEntity c = compraRepository.findById(d.getIdCompra()).orElseThrow();
            LineaEstadoCuentaDto l = new LineaEstadoCuentaDto();
            l.setIdDetalleEstado(d.getIdDetalleEstado());
            l.setIdCompra(d.getIdCompra());
            l.setIdCuota(d.getIdCuota());
            l.setModalidadPago(c.getModalidadPago());
            l.setFechaCompra(c.getFechaCompra());
            l.setTotalCuotas(c.getNumeroCuotas());
            l.setCapitalExigible(d.getCapitalExigible());
            l.setInteresCompensatorio(d.getInteresCompensatorio());
            l.setTotalLinea(d.getTotalLinea());

            if (d.getIdCuota() != null) {
                Integer numero = cuotaRepository.findById(d.getIdCuota()).map(PlanPagoCuotaEntity::getNumeroCuota).orElse(null);
                l.setNumeroCuota(numero);
                l.setDescripcion("Compra #" + c.getIdCompra() + " - cuota " + numero + " de " + c.getNumeroCuotas());
            } else {
                l.setDescripcion("Compra #" + c.getIdCompra() + " - pago a fin de mes");
            }

            BigDecimal mora = BigDecimal.ZERO.setScale(2);
            if (diasMora > 0 && c.getTasaMoraAplicada().signum() > 0) {
                BigDecimal iMora = calculo.tasaEfectiva(c.getTipoTasaMoraAplicada(), c.getTasaMoraAplicada(),
                        c.getPeriodoTasaMoraAplicada(), c.getCapitalizacionMoraAplicada(), diasMora);
                mora = calculo.interes(d.getTotalLinea(), iMora);
            }
            l.setInteresMoratorio(mora);
            lista.add(l);
        }
        return lista;
    }

    private DetalleEstadoCuentaEntity linea(Integer idCompra, Integer idCuota, BigDecimal capital, BigDecimal interes) {
        DetalleEstadoCuentaEntity d = new DetalleEstadoCuentaEntity();
        d.setIdCompra(idCompra);
        d.setIdCuota(idCuota);
        d.setCapitalExigible(capital);
        d.setInteresCompensatorio(interes);
        d.setTotalLinea(capital.add(interes));
        return d;
    }

    private EstadoCuentaEntity buscar(Integer idEstadoCuenta) {
        return estadoRepository.findById(idEstadoCuenta)
                .orElseThrow(() -> new NotFoundException("Estado de cuenta " + idEstadoCuenta + " no encontrado."));
    }
}
