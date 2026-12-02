package upc.demo.Service.Impl;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import upc.demo.Config.PasswordHasher;
import upc.demo.Dto.ClienteCreditoDto;
import upc.demo.Dto.CreditoDisponibleView;
import upc.demo.Entity.ClienteCreditoEntity;
import upc.demo.Entity.RolEntity;
import upc.demo.Entity.TiendaEntity;
import upc.demo.Entity.UsuarioEntity;
import upc.demo.Exception.BusinessException;
import upc.demo.Exception.NotFoundException;
import upc.demo.Repository.ClienteCreditoRepository;
import upc.demo.Repository.RolRepository;
import upc.demo.Repository.TiendaRepository;
import upc.demo.Repository.UsuarioRepository;
import upc.demo.Service.CalculoFinancieroService;
import upc.demo.Service.ClienteService;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class ClienteServiceImpl implements ClienteService {

    @Autowired
    private ClienteCreditoRepository clienteRepository;

    @Autowired
    private TiendaRepository tiendaRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private RolRepository rolRepository;

    @Autowired
    private CalculoFinancieroService calculo;

    @Value("${techcuotas.bcrp.tea-max-pen:1.15}")
    private BigDecimal teaMaxPen;

    @Value("${techcuotas.bcrp.tea-max-usd:0.95}")
    private BigDecimal teaMaxUsd;

    @Value("${techcuotas.bcrp.mora-max-pen:0.20}")
    private BigDecimal moraMaxPen;

    @Value("${techcuotas.bcrp.mora-max-usd:0.20}")
    private BigDecimal moraMaxUsd;

    @Override
    @Transactional(readOnly = true)
    public List<ClienteCreditoDto> listar(Integer idTienda) {
        Validar.requerido(idTienda, "idTienda");
        List<ClienteCreditoDto> lista = new ArrayList<>();
        for (ClienteCreditoEntity c : clienteRepository.findByIdTiendaOrderByApellidosAscNombresAsc(idTienda)) {
            lista.add(convertir(c));
        }
        return lista;
    }

    @Override
    @Transactional(readOnly = true)
    public ClienteCreditoDto obtener(Integer idCliente) {
        return convertir(buscar(idCliente));
    }

    @Override
    @Transactional
    public ClienteCreditoDto crear(ClienteCreditoDto dto) {
        Integer idTienda = Validar.requerido(dto.getIdTienda(), "tienda");
        TiendaEntity tienda = tiendaRepository.findById(idTienda)
                .orElseThrow(() -> new BusinessException("La tienda no existe."));
        if (!Boolean.TRUE.equals(tienda.getEstado())) {
            throw new BusinessException("La tienda está inactiva; no puede registrar clientes.");
        }

        ClienteCreditoEntity c = new ClienteCreditoEntity();
        c.setIdTienda(idTienda);
        copiar(dto, c);
        if (clienteRepository.existsByIdTiendaAndDni(idTienda, c.getDni())) {
            throw new BusinessException("Ya existe un cliente con DNI " + c.getDni() + " en esta tienda.");
        }
        c.setEstado(dto.getEstado() == null || dto.getEstado());
        c.setIdUsuario(cuentaCliente(dto, c));
        return convertir(clienteRepository.save(c));
    }

    @Override
    @Transactional
    public ClienteCreditoDto actualizar(Integer idCliente, ClienteCreditoDto dto) {
        ClienteCreditoEntity c = buscar(idCliente);
        String dniAnterior = c.getDni();
        copiar(dto, c);
        if (!c.getDni().equals(dniAnterior) && clienteRepository.existsByIdTiendaAndDni(c.getIdTienda(), c.getDni())) {
            throw new BusinessException("Ya existe un cliente con DNI " + c.getDni() + " en esta tienda.");
        }
        if (dto.getEstado() != null) {
            c.setEstado(dto.getEstado());
        }
        if (c.getIdUsuario() == null) {
            c.setIdUsuario(cuentaCliente(dto, c));
        }
        // Las compras ya registradas conservan su copia de tasas; el cambio aplica a compras nuevas.
        return convertir(clienteRepository.save(c));
    }

    @Override
    @Transactional
    public ClienteCreditoDto cambiarEstado(Integer idCliente, Boolean estado) {
        ClienteCreditoEntity c = buscar(idCliente);
        c.setEstado(Validar.requerido(estado, "estado"));
        return convertir(clienteRepository.save(c));
    }

    // ---------------------------------------------------------
    // Validación de datos personales y condiciones de crédito
    // ---------------------------------------------------------
    private void copiar(ClienteCreditoDto dto, ClienteCreditoEntity c) {
        c.setDni(Validar.digitos(dto.getDni(), "DNI", 8));
        c.setNombres(Validar.texto(dto.getNombres(), "nombres", 100));
        c.setApellidos(Validar.texto(dto.getApellidos(), "apellidos", 100));
        c.setTelefono(Validar.opcional(dto.getTelefono(), "teléfono", 20));
        c.setDireccion(Validar.opcional(dto.getDireccion(), "dirección", 200));
        c.setMoneda(dto.getMoneda() == null ? "PEN" : Validar.catalogo(dto.getMoneda(), "moneda", Validar.MONEDAS));
        c.setLimiteCredito(Validar.positivo(dto.getLimiteCredito(), "límite de crédito").setScale(2, RoundingMode.HALF_UP));

        // Tasa compensatoria (obligatoria y mayor que cero)
        c.setTipoTasa(Validar.catalogo(dto.getTipoTasa(), "tipo de tasa", Validar.TIPOS_TASA));
        c.setTasaInteres(Validar.positivo(dto.getTasaInteres(), "tasa de interés").setScale(9, RoundingMode.HALF_UP));
        c.setPeriodoTasa(Validar.catalogo(dto.getPeriodoTasa(), "periodo de la tasa", Validar.PERIODOS));
        c.setCapitalizacionTasa(capitalizacion(c.getTipoTasa(), c.getPeriodoTasa(), dto.getCapitalizacionTasa(), "tasa compensatoria"));

        // Tasa moratoria (puede ser cero)
        BigDecimal tasaMora = dto.getTasaMora() == null ? BigDecimal.ZERO : dto.getTasaMora();
        if (tasaMora.signum() < 0) {
            throw new BusinessException("La tasa moratoria no puede ser negativa.");
        }
        c.setTasaMora(tasaMora.setScale(9, RoundingMode.HALF_UP));
        c.setTipoTasaMora(dto.getTipoTasaMora() == null ? "EFECTIVA"
                : Validar.catalogo(dto.getTipoTasaMora(), "tipo de tasa moratoria", Validar.TIPOS_TASA));
        c.setPeriodoTasaMora(dto.getPeriodoTasaMora() == null ? "ANUAL"
                : Validar.catalogo(dto.getPeriodoTasaMora(), "periodo de la tasa moratoria", Validar.PERIODOS));
        c.setCapitalizacionMora(tasaMora.signum() == 0 && dto.getCapitalizacionMora() == null ? null
                : capitalizacion(c.getTipoTasaMora(), c.getPeriodoTasaMora(), dto.getCapitalizacionMora(), "tasa moratoria"));

        // Validación de topes máximos de tasa BCRP (Circular N.° 0008-2021-BCRP)
        validarTopesBcrp(c);

        // Ciclo de facturación
        c.setDiaCorte(Validar.rango(dto.getDiaCorte(), "día de corte", 1, 28));
        c.setHoraCorte(dto.getHoraCorte() == null ? LocalTime.of(23, 59, 59) : dto.getHoraCorte());
        c.setDiaPago(Validar.rango(dto.getDiaPago(), "día de pago", 1, 28));
        c.setPlazoMaximoMeses(Validar.rango(dto.getPlazoMaximoMeses(), "plazo máximo en meses", 1, 360));
    }

    /** Valida que la TEA equivalente (compensatoria y moratoria) no supere los topes BCRP configurados. */
    private void validarTopesBcrp(ClienteCreditoEntity c) {
        boolean usd = "USD".equalsIgnoreCase(c.getMoneda());
        BigDecimal topeComp = usd ? teaMaxUsd : teaMaxPen;
        BigDecimal teaComp = calculo.tasaEfectiva(
                c.getTipoTasa(), c.getTasaInteres(), c.getPeriodoTasa(), c.getCapitalizacionTasa(),
                CalculoFinancieroService.DIAS_ANIO);
        if (teaComp.compareTo(topeComp) > 0) {
            throw new BusinessException("La tasa compensatoria equivalente ("
                    + porcentaje(teaComp) + " TEA) supera el tope máximo permitido por el BCRP ("
                    + porcentaje(topeComp) + " TEA para " + c.getMoneda() + ").");
        }

        if (c.getTasaMora() != null && c.getTasaMora().signum() > 0) {
            BigDecimal topeMora = usd ? moraMaxUsd : moraMaxPen;
            BigDecimal teaMora = calculo.tasaEfectiva(
                    c.getTipoTasaMora(), c.getTasaMora(), c.getPeriodoTasaMora(), c.getCapitalizacionMora(),
                    CalculoFinancieroService.DIAS_ANIO);
            if (teaMora.compareTo(topeMora) > 0) {
                throw new BusinessException("La tasa moratoria equivalente ("
                        + porcentaje(teaMora) + " TEA) supera el tope máximo permitido por el BCRP ("
                        + porcentaje(topeMora) + " TEA para " + c.getMoneda() + ").");
            }
        }
    }

    private static String porcentaje(BigDecimal tasa) {
        return tasa.multiply(BigDecimal.valueOf(100)).setScale(2, RoundingMode.HALF_UP).toPlainString() + " %";
    }

    /** Una tasa NOMINAL exige capitalización (menor o igual que el periodo); una EFECTIVA no la lleva. */
    private String capitalizacion(String tipo, String periodo, String capitalizacion, String nombre) {
        if ("EFECTIVA".equals(tipo)) {
            return null;
        }
        String cap = Validar.catalogo(capitalizacion, "capitalización de la " + nombre, Validar.PERIODOS);
        if ("ANUAL".equals(cap)) {
            throw new BusinessException("La capitalización de la " + nombre + " no puede ser ANUAL.");
        }
        if (calculo.diasPeriodo(cap) > calculo.diasPeriodo(periodo)) {
            throw new BusinessException("La capitalización de la " + nombre + " no puede ser mayor que su periodo.");
        }
        return cap;
    }

    /**
     * Si el formulario trae username/password/email, crea la cuenta CLIENTE para "Mi cuenta".
     * Si el username ya existe y es CLIENTE (el vecino compra en otra tienda), se vincula esa cuenta.
     */
    private Integer cuentaCliente(ClienteCreditoDto dto, ClienteCreditoEntity c) {
        if (dto.getUsername() == null || dto.getUsername().isBlank()) {
            return dto.getIdUsuario();
        }
        RolEntity rolCliente = rolRepository.findByNombre("CLIENTE")
                .orElseThrow(() -> new BusinessException("No existe el rol CLIENTE en la BD."));
        String username = Validar.texto(dto.getUsername(), "username", 50);

        UsuarioEntity existente = usuarioRepository.findByUsername(username).orElse(null);
        if (existente != null) {
            if (!existente.getIdRol().equals(rolCliente.getIdRol())) {
                throw new BusinessException("El usuario " + username + " ya existe y no es de tipo CLIENTE.");
            }
            return existente.getIdUsuario();
        }
        if (dto.getPassword() == null || dto.getPassword().length() < 6) {
            throw new BusinessException("La contraseña del cliente debe tener al menos 6 caracteres.");
        }
        String email = Validar.email(dto.getEmail());
        if (usuarioRepository.existsByEmail(email)) {
            throw new BusinessException("El email ya está registrado.");
        }
        UsuarioEntity u = new UsuarioEntity();
        u.setUsername(username);
        u.setEmail(email);
        u.setNombresCompletos(c.getNombres() + " " + c.getApellidos());
        u.setPasswordHash(PasswordHasher.hash(dto.getPassword()));
        u.setIdRol(rolCliente.getIdRol());
        u.setEstado(true);
        return usuarioRepository.save(u).getIdUsuario();
    }

    private ClienteCreditoEntity buscar(Integer idCliente) {
        return clienteRepository.findById(idCliente)
                .orElseThrow(() -> new NotFoundException("Cliente " + idCliente + " no encontrado."));
    }

    private ClienteCreditoDto convertir(ClienteCreditoEntity c) {
        ClienteCreditoDto dto = new ClienteCreditoDto();
        dto.setIdCliente(c.getIdCliente());
        dto.setIdTienda(c.getIdTienda());
        dto.setIdUsuario(c.getIdUsuario());
        dto.setDni(c.getDni());
        dto.setNombres(c.getNombres());
        dto.setApellidos(c.getApellidos());
        dto.setTelefono(c.getTelefono());
        dto.setDireccion(c.getDireccion());
        dto.setMoneda(c.getMoneda());
        dto.setLimiteCredito(c.getLimiteCredito());
        dto.setTipoTasa(c.getTipoTasa());
        dto.setTasaInteres(c.getTasaInteres());
        dto.setPeriodoTasa(c.getPeriodoTasa());
        dto.setCapitalizacionTasa(c.getCapitalizacionTasa());
        dto.setTipoTasaMora(c.getTipoTasaMora());
        dto.setTasaMora(c.getTasaMora());
        dto.setPeriodoTasaMora(c.getPeriodoTasaMora());
        dto.setCapitalizacionMora(c.getCapitalizacionMora());
        dto.setDiaCorte(c.getDiaCorte());
        dto.setHoraCorte(c.getHoraCorte());
        dto.setDiaPago(c.getDiaPago());
        dto.setPlazoMaximoMeses(c.getPlazoMaximoMeses());
        dto.setEstado(c.getEstado());
        dto.setFechaRegistro(c.getFechaRegistro());
        if (c.getIdCliente() != null) {
            CreditoDisponibleView credito = clienteRepository.creditoDisponible(c.getIdCliente()).orElse(null);
            if (credito != null) {
                dto.setCreditoUtilizado(credito.getCreditoUtilizado());
                dto.setCreditoDisponible(credito.getCreditoDisponible());
            }
        }
        if (c.getIdUsuario() != null) {
            usuarioRepository.findById(c.getIdUsuario()).ifPresent(u -> {
                dto.setUsername(u.getUsername());
                dto.setEmail(u.getEmail());
            });
        }
        return dto;   // la contraseña nunca se devuelve
    }
}
