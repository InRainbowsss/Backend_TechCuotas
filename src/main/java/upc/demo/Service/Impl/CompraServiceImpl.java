package upc.demo.Service.Impl;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import upc.demo.Dto.CicloDto;
import upc.demo.Dto.CompraRequestDto;
import upc.demo.Dto.CompraResponseDto;
import upc.demo.Dto.CreditoDisponibleView;
import upc.demo.Dto.CuotaDto;
import upc.demo.Dto.DetalleCompraDto;
import upc.demo.Dto.ItemCompraDto;
import upc.demo.Entity.ClienteCreditoEntity;
import upc.demo.Entity.CompraCreditoEntity;
import upc.demo.Entity.DetalleCompraEntity;
import upc.demo.Entity.PlanPagoCuotaEntity;
import upc.demo.Entity.ProductoEntity;
import upc.demo.Entity.TiendaEntity;
import upc.demo.Exception.BusinessException;
import upc.demo.Exception.NotFoundException;
import upc.demo.Repository.ClienteCreditoRepository;
import upc.demo.Repository.CompraCreditoRepository;
import upc.demo.Repository.DetalleCompraRepository;
import upc.demo.Repository.PlanPagoCuotaRepository;
import upc.demo.Repository.ProductoRepository;
import upc.demo.Repository.TiendaRepository;
import upc.demo.Service.CalculoFinancieroService;
import upc.demo.Service.CompraService;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class CompraServiceImpl implements CompraService {

    @Autowired
    private CompraCreditoRepository compraRepository;

    @Autowired
    private DetalleCompraRepository detalleRepository;

    @Autowired
    private PlanPagoCuotaRepository cuotaRepository;

    @Autowired
    private ClienteCreditoRepository clienteRepository;

    @Autowired
    private ProductoRepository productoRepository;

    @Autowired
    private TiendaRepository tiendaRepository;

    @Autowired
    private CalculoFinancieroService calculo;

    @Override
    @Transactional(readOnly = true)
    public CompraResponseDto previsualizar(CompraRequestDto request) {
        return calcular(request);
    }

    // =========================================================
    // 7.4 RegistrarVenta (todo en una sola transacción; los triggers
    // diferidos de la BD validan el cronograma al confirmar)
    // =========================================================
    @Override
    @Transactional
    public CompraResponseDto registrar(CompraRequestDto request) {
        CompraResponseDto plan = calcular(request);
        ClienteCreditoEntity cliente = clienteRepository.findById(plan.getIdCliente()).orElseThrow();

        CompraCreditoEntity compra = new CompraCreditoEntity();
        compra.setIdCliente(plan.getIdCliente());
        compra.setIdTienda(plan.getIdTienda());
        compra.setFechaCompra(plan.getFechaCompra());
        compra.setModalidadPago(plan.getModalidadPago());
        compra.setNumeroCuotas(plan.getNumeroCuotas());
        compra.setMontoTotal(plan.getMontoTotal());
        compra.setFechaCorteAplicable(plan.getFechaCorteAplicable());
        compra.setFechaPagoCorrespondiente(plan.getFechaPagoCorrespondiente());
        compra.setDiasGracia(plan.getDiasGracia());
        compra.setCapitalCapitalizado(plan.getCapitalCapitalizado());   // null en FIN_DE_MES
        // Copia de las condiciones vigentes del cliente
        compra.setMonedaAplicada(cliente.getMoneda());
        compra.setTipoTasaAplicada(cliente.getTipoTasa());
        compra.setTasaAplicada(cliente.getTasaInteres());
        compra.setPeriodoTasaAplicada(cliente.getPeriodoTasa());
        compra.setCapitalizacionTasaAplicada(cliente.getCapitalizacionTasa());
        compra.setTipoTasaMoraAplicada(cliente.getTipoTasaMora());
        compra.setTasaMoraAplicada(cliente.getTasaMora());
        compra.setPeriodoTasaMoraAplicada(cliente.getPeriodoTasaMora());
        compra.setCapitalizacionMoraAplicada(cliente.getCapitalizacionMora());
        compra.setEstado("VIGENTE");
        compra = compraRepository.save(compra);

        for (DetalleCompraDto d : plan.getDetalles()) {
            DetalleCompraEntity det = new DetalleCompraEntity();
            det.setIdCompra(compra.getIdCompra());
            det.setIdTienda(compra.getIdTienda());
            det.setIdProducto(d.getIdProducto());
            det.setCantidad(d.getCantidad());
            det.setPrecioUnitario(d.getPrecioUnitario());
            det.setSubtotal(d.getSubtotal());
            detalleRepository.save(det);
        }

        if ("CUOTAS".equals(compra.getModalidadPago())) {
            for (CuotaDto q : plan.getCronograma()) {
                PlanPagoCuotaEntity cuota = new PlanPagoCuotaEntity();
                cuota.setIdCompra(compra.getIdCompra());
                cuota.setNumeroCuota(q.getNumeroCuota());
                cuota.setFechaVencimiento(q.getFechaVencimiento());
                cuota.setSaldoInicial(q.getSaldoInicial());
                cuota.setCuotaFija(q.getCuotaFija());
                cuota.setInteres(q.getInteres());
                cuota.setAmortizacion(q.getAmortizacion());
                cuota.setSaldoInsoluto(q.getSaldoInsoluto());
                cuota.setEstadoPago("PENDIENTE");
                cuotaRepository.save(cuota);
            }
        }
        compraRepository.flush();    // ejecuta los INSERT y los triggers dentro de la transacción
        return convertir(compra);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CompraResponseDto> listarPorTienda(Integer idTienda) {
        List<CompraResponseDto> lista = new ArrayList<>();
        for (CompraCreditoEntity c : compraRepository.findByIdTiendaOrderByFechaCompraDescIdCompraDesc(idTienda)) {
            lista.add(resumen(c));
        }
        return lista;
    }

    @Override
    @Transactional(readOnly = true)
    public List<CompraResponseDto> listarPorCliente(Integer idCliente) {
        List<CompraResponseDto> lista = new ArrayList<>();
        for (CompraCreditoEntity c : compraRepository.findByIdClienteOrderByFechaCompraDescIdCompraDesc(idCliente)) {
            lista.add(resumen(c));
        }
        return lista;
    }

    @Override
    @Transactional(readOnly = true)
    public CompraResponseDto obtener(Integer idCompra) {
        CompraCreditoEntity c = compraRepository.findById(idCompra)
                .orElseThrow(() -> new NotFoundException("Compra " + idCompra + " no encontrada."));
        return convertir(c);
    }

    // =========================================================
    // Validaciones y cálculo (compartido por previsualizar y registrar)
    // =========================================================
    private CompraResponseDto calcular(CompraRequestDto r) {
        Integer idTienda = Validar.requerido(r.getIdTienda(), "tienda");
        Integer idCliente = Validar.requerido(r.getIdCliente(), "cliente");

        TiendaEntity tienda = tiendaRepository.findById(idTienda)
                .orElseThrow(() -> new BusinessException("La tienda no existe."));
        if (!Boolean.TRUE.equals(tienda.getEstado())) {
            throw new BusinessException("La tienda está inactiva; no puede registrar nuevas operaciones.");
        }
        ClienteCreditoEntity cliente = clienteRepository.findByIdClienteAndIdTienda(idCliente, idTienda)
                .orElseThrow(() -> new BusinessException("Cliente no válido para la tienda."));
        if (!Boolean.TRUE.equals(cliente.getEstado())) {
            throw new BusinessException("El cliente está inactivo y no puede registrar nuevas compras.");
        }

        String modalidad = Validar.texto(r.getModalidadPago(), "modalidad de pago", 15).toUpperCase();
        if (!modalidad.equals("FIN_DE_MES") && !modalidad.equals("CUOTAS")) {
            throw new BusinessException("La modalidad debe ser FIN_DE_MES o CUOTAS.");
        }

        LocalDateTime fechaCompra = r.getFechaCompra() == null ? LocalDateTime.now() : r.getFechaCompra();
        if (fechaCompra.isAfter(LocalDateTime.now().plusMinutes(5))) {
            throw new BusinessException("La fecha de compra no puede ser futura.");
        }

        if (r.getItems() == null || r.getItems().isEmpty()) {
            throw new BusinessException("Agregue al menos un producto o servicio.");
        }

        // ---- Productos: monto total = Σ redondear(cantidad × precio de crédito, 2) ----
        List<DetalleCompraDto> detalles = new ArrayList<>();
        BigDecimal montoTotal = BigDecimal.ZERO;
        for (ItemCompraDto item : r.getItems()) {
            Integer idProducto = Validar.requerido(item.getIdProducto(), "producto");
            ProductoEntity p = productoRepository.findByIdProductoAndIdTienda(idProducto, idTienda)
                    .orElseThrow(() -> new BusinessException("Producto " + idProducto + " no disponible en la tienda."));
            if (!Boolean.TRUE.equals(p.getEstado())) {
                throw new BusinessException("El producto " + p.getNombre() + " está inactivo.");
            }
            if (modalidad.equals("FIN_DE_MES") && !Boolean.TRUE.equals(p.getPermiteFinMes())) {
                throw new BusinessException("El producto " + p.getNombre() + " no permite pago a fin de mes.");
            }
            if (modalidad.equals("CUOTAS") && !Boolean.TRUE.equals(p.getPermiteCuotas())) {
                throw new BusinessException("El producto " + p.getNombre() + " no permite pago en cuotas.");
            }
            if (item.getCantidad() == null || item.getCantidad().signum() <= 0) {
                throw new BusinessException("Cantidad inválida para " + p.getNombre() + ".");
            }
            if (item.getCantidad().stripTrailingZeros().scale() > 0) {
                throw new BusinessException("La cantidad de " + p.getNombre() + " debe ser un número entero.");
            }
            BigDecimal cantidad = item.getCantidad().setScale(2, RoundingMode.HALF_UP);
            BigDecimal subtotal = calculo.redondearDinero(cantidad.multiply(p.getPrecioCredito()));
            montoTotal = montoTotal.add(subtotal);
            detalles.add(detalle(null, p.getIdProducto(), p.getCodigo(), p.getNombre(),
                    cantidad, p.getPrecioCredito(), subtotal));
        }

        // ---- Número de cuotas vs. plazo máximo ----
        int numeroCuotas;
        if (modalidad.equals("CUOTAS")) {
            Integer n = Validar.requerido(r.getNumeroCuotas(), "número de cuotas");
            if (n < 2) {
                throw new BusinessException("En la modalidad CUOTAS el número de cuotas debe ser 2 o más.");
            }
            if (n > cliente.getPlazoMaximoMeses()) {
                throw new BusinessException("Compra rechazada. El número de cuotas solicitado (" + n
                        + ") supera el plazo máximo autorizado para el cliente (" + cliente.getPlazoMaximoMeses() + " meses).");
            }
            numeroCuotas = n;
        } else {
            numeroCuotas = 1;
        }

        // ---- Ciclo, capitalización y cronograma ----
        CicloDto ciclo = calculo.calcularCiclo(fechaCompra, cliente.getDiaCorte(), cliente.getHoraCorte(), cliente.getDiaPago());
        BigDecimal tem = calculo.tasaEfectiva(cliente.getTipoTasa(), cliente.getTasaInteres(), cliente.getPeriodoTasa(),
                cliente.getCapitalizacionTasa(), CalculoFinancieroService.DIAS_MES);
        BigDecimal iG = calculo.tasaEfectiva(cliente.getTipoTasa(), cliente.getTasaInteres(), cliente.getPeriodoTasa(),
                cliente.getCapitalizacionTasa(), ciclo.getDiasGracia());

        CompraResponseDto res = new CompraResponseDto();
        res.setIdCliente(idCliente);
        res.setNombreCliente(cliente.getNombres() + " " + cliente.getApellidos());
        res.setIdTienda(idTienda);
        res.setFechaCompra(fechaCompra);
        res.setModalidadPago(modalidad);
        res.setNumeroCuotas(numeroCuotas);
        res.setMontoTotal(montoTotal);
        res.setFechaCorteAplicable(ciclo.getFechaCorte());
        res.setFechaPagoCorrespondiente(ciclo.getFechaPago());
        res.setDiasGracia(ciclo.getDiasGracia());
        res.setTasaGracia(iG);
        res.setMoneda(cliente.getMoneda());
        res.setTipoTasa(cliente.getTipoTasa());
        res.setTasa(cliente.getTasaInteres());
        res.setPeriodoTasa(cliente.getPeriodoTasa());
        res.setCapitalizacionTasa(cliente.getCapitalizacionTasa());
        res.setTem(tem);
        res.setDetalles(detalles);
        res.setEstado("SIMULACION");

        BigDecimal exposicion;
        if (modalidad.equals("CUOTAS")) {
            BigDecimal capitalCap = calculo.capitalizar(montoTotal, iG);
            List<CuotaDto> cronograma = calculo.generarCronograma(capitalCap, tem, numeroCuotas, ciclo.getFechaPago());
            res.setCapitalCapitalizado(capitalCap);
            res.setCronograma(cronograma);
            completarTotalesCuotas(res, cronograma);
            exposicion = capitalCap;        // igual que el trigger fn_validar_limite_credito
        } else {
            BigDecimal interes = calculo.interes(montoTotal, iG);
            res.setInteresCompensatorio(interes);
            res.setTotalIntereses(interes);
            res.setTotalAPagar(montoTotal.add(interes));
            res.setTcea(calculo.tcea(montoTotal, List.of(montoTotal.add(interes)), List.of(ciclo.getDiasGracia())));
            exposicion = montoTotal;
        }

        // ---- Límite de crédito ----
        BigDecimal disponible = clienteRepository.creditoDisponible(idCliente)
                .map(CreditoDisponibleView::getCreditoDisponible)
                .orElse(cliente.getLimiteCredito());
        res.setCreditoDisponible(disponible);
        if (exposicion.compareTo(disponible) > 0) {
            throw new BusinessException("Compra rechazada. El monto de la operación (" + exposicion
                    + ") excede el crédito disponible del cliente (" + disponible + ").");
        }
        return res;
    }

    private void completarTotalesCuotas(CompraResponseDto res, List<CuotaDto> cronograma) {
        BigDecimal total = BigDecimal.ZERO;
        List<BigDecimal> flujos = new ArrayList<>();
        List<Integer> dias = new ArrayList<>();
        for (int k = 0; k < cronograma.size(); k++) {
            total = total.add(cronograma.get(k).getCuotaFija());
            flujos.add(cronograma.get(k).getCuotaFija());
            dias.add(res.getDiasGracia() + CalculoFinancieroService.DIAS_MES * (k + 1));
        }
        res.setCuotaFija(cronograma.get(0).getCuotaFija());
        res.setTotalAPagar(total);
        res.setTotalIntereses(total.subtract(res.getMontoTotal()));
        res.setTcea(calculo.tcea(res.getMontoTotal(), flujos, dias));
    }

    // =========================================================
    // Conversión de una compra guardada
    // =========================================================
    private CompraResponseDto resumen(CompraCreditoEntity c) {
        CompraResponseDto res = new CompraResponseDto();
        res.setIdCompra(c.getIdCompra());
        res.setIdCliente(c.getIdCliente());
        clienteRepository.findById(c.getIdCliente())
                .ifPresent(cl -> res.setNombreCliente(cl.getNombres() + " " + cl.getApellidos()));
        res.setIdTienda(c.getIdTienda());
        res.setFechaCompra(c.getFechaCompra());
        res.setModalidadPago(c.getModalidadPago());
        res.setNumeroCuotas(c.getNumeroCuotas());
        res.setMontoTotal(c.getMontoTotal());
        res.setFechaCorteAplicable(c.getFechaCorteAplicable());
        res.setFechaPagoCorrespondiente(c.getFechaPagoCorrespondiente());
        res.setDiasGracia(c.getDiasGracia());
        res.setCapitalCapitalizado(c.getCapitalCapitalizado());
        res.setMoneda(c.getMonedaAplicada());
        res.setTipoTasa(c.getTipoTasaAplicada());
        res.setTasa(c.getTasaAplicada());
        res.setPeriodoTasa(c.getPeriodoTasaAplicada());
        res.setCapitalizacionTasa(c.getCapitalizacionTasaAplicada());
        res.setEstado(c.getEstado());
        return res;
    }

    private CompraResponseDto convertir(CompraCreditoEntity c) {
        CompraResponseDto res = resumen(c);
        res.setTem(calculo.tasaEfectiva(c.getTipoTasaAplicada(), c.getTasaAplicada(), c.getPeriodoTasaAplicada(),
                c.getCapitalizacionTasaAplicada(), CalculoFinancieroService.DIAS_MES));
        res.setTasaGracia(calculo.tasaEfectiva(c.getTipoTasaAplicada(), c.getTasaAplicada(), c.getPeriodoTasaAplicada(),
                c.getCapitalizacionTasaAplicada(), c.getDiasGracia()));

        for (DetalleCompraEntity d : detalleRepository.findByIdCompraOrderByIdDetalleAsc(c.getIdCompra())) {
            ProductoEntity p = productoRepository.findById(d.getIdProducto()).orElse(null);
            res.getDetalles().add(detalle(d.getIdDetalle(), d.getIdProducto(),
                    p != null ? p.getCodigo() : null, p != null ? p.getNombre() : null,
                    d.getCantidad(), d.getPrecioUnitario(), d.getSubtotal()));
        }

        if ("CUOTAS".equals(c.getModalidadPago())) {
            for (PlanPagoCuotaEntity q : cuotaRepository.findByIdCompraOrderByNumeroCuotaAsc(c.getIdCompra())) {
                res.getCronograma().add(new CuotaDto(q.getIdCuota(), q.getNumeroCuota(), q.getFechaVencimiento(),
                        q.getSaldoInicial(), q.getInteres(), q.getAmortizacion(), q.getCuotaFija(),
                        q.getSaldoInsoluto(), q.getEstadoPago()));
            }
            if (!res.getCronograma().isEmpty()) {
                completarTotalesCuotas(res, res.getCronograma());
            }
        } else {
            BigDecimal interes = calculo.interes(c.getMontoTotal(), res.getTasaGracia());
            res.setInteresCompensatorio(interes);
            res.setTotalIntereses(interes);
            res.setTotalAPagar(c.getMontoTotal().add(interes));
            res.setTcea(calculo.tcea(c.getMontoTotal(), List.of(c.getMontoTotal().add(interes)), List.of(c.getDiasGracia())));
        }
        clienteRepository.creditoDisponible(c.getIdCliente())
                .ifPresent(v -> res.setCreditoDisponible(v.getCreditoDisponible()));
        return res;
    }
    private static DetalleCompraDto detalle(Integer idDetalle, Integer idProducto, String codigo, String nombre,
                                            BigDecimal cantidad, BigDecimal precio, BigDecimal subtotal) {
        DetalleCompraDto d = new DetalleCompraDto();
        d.setIdDetalle(idDetalle);
        d.setIdProducto(idProducto);
        d.setCodigo(codigo);
        d.setNombreProducto(nombre);
        d.setCantidad(cantidad);
        d.setPrecioUnitario(precio);
        d.setSubtotal(subtotal);
        return d;
    }
}
