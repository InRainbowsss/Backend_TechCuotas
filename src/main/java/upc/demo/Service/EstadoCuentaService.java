package upc.demo.Service;

import upc.demo.Dto.EstadoCuentaDto;
import upc.demo.Dto.GenerarCorteRequestDto;
import upc.demo.Dto.GenerarPendientesRequestDto;
import upc.demo.Dto.LiquidacionPagoDto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public interface EstadoCuentaService {

    /** Rutina GenerarCorte (idempotente). */
    EstadoCuentaDto generarCorte(GenerarCorteRequestDto request);

    /** Genera todos los cortes pendientes de los clientes de una tienda hasta la fecha de referencia. */
    List<EstadoCuentaDto> generarPendientes(GenerarPendientesRequestDto request);

    List<EstadoCuentaDto> listarPorTienda(Integer idTienda);

    List<EstadoCuentaDto> listarPorCliente(Integer idCliente);

    /** Detalle del estado de cuenta con la mora calculada a la fecha de consulta. */
    EstadoCuentaDto obtener(Integer idEstadoCuenta, LocalDate fechaConsulta);

    /** Total exacto a pagar en una fecha, con la distribución por prelación. */
    LiquidacionPagoDto liquidar(Integer idEstadoCuenta, LocalDateTime fechaPagoReal);

    void actualizarVencimientos();
}
