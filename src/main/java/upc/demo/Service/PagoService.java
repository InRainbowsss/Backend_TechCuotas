package upc.demo.Service;

import upc.demo.Dto.HistorialPagoView;
import upc.demo.Dto.PagoRequestDto;
import upc.demo.Dto.PagoResponseDto;

import java.util.List;

public interface PagoService {

    /** Rutina RegistrarPago: solo acepta el pago total exacto y lo distribuye por prelación. */
    PagoResponseDto registrar(PagoRequestDto request);

    PagoResponseDto obtener(Integer idPago);

    List<HistorialPagoView> historialTienda(Integer idTienda);

    List<HistorialPagoView> historialCliente(Integer idCliente);
}
