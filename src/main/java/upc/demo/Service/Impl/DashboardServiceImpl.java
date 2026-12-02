package upc.demo.Service.Impl;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import upc.demo.Dto.CreditoDisponibleView;
import upc.demo.Dto.CuotaPendienteView;
import upc.demo.Dto.DashboardTiendaDto;
import upc.demo.Dto.EstadoCuentaDto;
import upc.demo.Dto.ResumenClienteDto;
import upc.demo.Entity.ClienteCreditoEntity;
import upc.demo.Entity.EstadoCuentaEntity;
import upc.demo.Entity.TiendaEntity;
import upc.demo.Exception.NotFoundException;
import upc.demo.Repository.ClienteCreditoRepository;
import upc.demo.Repository.CompraCreditoRepository;
import upc.demo.Repository.EstadoCuentaRepository;
import upc.demo.Repository.PagoRepository;
import upc.demo.Repository.PlanPagoCuotaRepository;
import upc.demo.Repository.TiendaRepository;
import upc.demo.Service.DashboardService;
import upc.demo.Service.EstadoCuentaService;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class DashboardServiceImpl implements DashboardService {

    @Autowired
    private TiendaRepository tiendaRepository;

    @Autowired
    private ClienteCreditoRepository clienteRepository;

    @Autowired
    private CompraCreditoRepository compraRepository;

    @Autowired
    private EstadoCuentaRepository estadoRepository;

    @Autowired
    private PlanPagoCuotaRepository cuotaRepository;

    @Autowired
    private PagoRepository pagoRepository;

    @Autowired
    private EstadoCuentaService estadoCuentaService;

    @Override
    @Transactional
    public DashboardTiendaDto tienda(Integer idTienda) {
        TiendaEntity tienda = tiendaRepository.findById(idTienda)
                .orElseThrow(() -> new NotFoundException("Tienda " + idTienda + " no encontrada."));
        estadoRepository.actualizarVencimientos();

        LocalDate hoy = LocalDate.now();
        LocalDateTime inicioMes = hoy.withDayOfMonth(1).atStartOfDay();
        LocalDateTime inicioSiguiente = inicioMes.plusMonths(1);

        DashboardTiendaDto d = new DashboardTiendaDto();
        d.setIdTienda(idTienda);
        d.setNombreTienda(tienda.getNombreComercial());
        d.setFecha(hoy);
        d.setVentasMes(compraRepository.ventasEntre(idTienda, inicioMes, inicioSiguiente));
        d.setCobradoMes(pagoRepository.cobradoEntre(idTienda, inicioMes, inicioSiguiente));
        d.setClientesActivos(clienteRepository.countByIdTiendaAndEstadoTrue(idTienda));

        BigDecimal linea = BigDecimal.ZERO;
        BigDecimal usado = BigDecimal.ZERO;
        for (CreditoDisponibleView v : clienteRepository.creditoDisponiblePorTienda(idTienda)) {
            linea = linea.add(v.getLimiteCredito());
            usado = usado.add(v.getCreditoUtilizado());
        }
        d.setLineaOtorgada(linea);
        d.setCreditoUtilizado(usado);

        d.setComprasVigentes(compraRepository.countByIdTiendaAndEstado(idTienda, "VIGENTE"));
        d.setComprasVencidas(compraRepository.countByIdTiendaAndEstado(idTienda, "VENCIDA"));
        d.setComprasPagadas(compraRepository.countByIdTiendaAndEstado(idTienda, "PAGADA"));
        d.setEstadosPendientes(estadoRepository.countByIdTiendaAndEstado(idTienda, "PENDIENTE"));
        d.setEstadosVencidos(estadoRepository.countByIdTiendaAndEstado(idTienda, "VENCIDO"));
        d.setEstadosPagados(estadoRepository.countByIdTiendaAndEstado(idTienda, "PAGADO"));
        d.setProximasCuotas(cuotaRepository.proximasCuotasTienda(idTienda));
        d.setCuotasVencidas(cuotaRepository.cuotasVencidasTienda(idTienda));

        for (EstadoCuentaEntity ec : estadoRepository.findByIdTiendaAndEstadoInOrderByFechaPagoAsc(
                idTienda, List.of("PENDIENTE", "VENCIDO"))) {
            EstadoCuentaDto dto = estadoCuentaService.obtener(ec.getIdEstadoCuenta(), hoy);
            dto.getLineas().clear();
            d.getEstadosPorCobrar().add(dto);
        }
        return d;
    }

    @Override
    @Transactional
    public ResumenClienteDto cliente(Integer idCliente) {
        ClienteCreditoEntity c = clienteRepository.findById(idCliente)
                .orElseThrow(() -> new NotFoundException("Cliente " + idCliente + " no encontrado."));
        estadoRepository.actualizarVencimientos();
        LocalDate hoy = LocalDate.now();

        ResumenClienteDto r = new ResumenClienteDto();
        r.setIdCliente(idCliente);
        r.setNombreCliente(c.getNombres() + " " + c.getApellidos());
        r.setIdTienda(c.getIdTienda());
        tiendaRepository.findById(c.getIdTienda()).ifPresent(t -> r.setNombreTienda(t.getNombreComercial()));
        r.setMoneda(c.getMoneda());
        r.setLimiteCredito(c.getLimiteCredito());
        clienteRepository.creditoDisponible(idCliente).ifPresent(v -> {
            r.setCreditoUtilizado(v.getCreditoUtilizado());
            r.setCreditoDisponible(v.getCreditoDisponible());
        });
        r.setComprasActivas(compraRepository.countByIdClienteAndEstadoIn(idCliente, List.of("VIGENTE", "VENCIDA")));

        List<CuotaPendienteView> cuotas = cuotaRepository.proximasCuotasCliente(idCliente);
        r.setProximasCuotas(cuotas);

        LocalDate proxima = cuotas.isEmpty() ? null : cuotas.get(0).getFechaVencimiento();
        for (EstadoCuentaEntity ec : estadoRepository.findByIdClienteOrderByFechaCorteDescIdEstadoCuentaDesc(idCliente)) {
            if ("PENDIENTE".equals(ec.getEstado()) || "VENCIDO".equals(ec.getEstado())) {
                r.getEstadosPorPagar().add(estadoCuentaService.obtener(ec.getIdEstadoCuenta(), hoy));
                if (proxima == null || ec.getFechaPago().isBefore(proxima)) {
                    proxima = ec.getFechaPago();
                }
            }
        }
        r.setProximaFechaPago(proxima);

        List<upc.demo.Dto.HistorialPagoView> pagos = pagoRepository.historialCliente(idCliente);
        r.setUltimosPagos(pagos.size() > 5 ? pagos.subList(0, 5) : pagos);
        return r;
    }
}
