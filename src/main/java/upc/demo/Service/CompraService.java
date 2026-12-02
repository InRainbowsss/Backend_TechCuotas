package upc.demo.Service;

import upc.demo.Dto.CompraRequestDto;
import upc.demo.Dto.CompraResponseDto;

import java.util.List;

public interface CompraService {

    /** Calcula todo (ciclo, capitalización, cronograma) sin guardar. */
    CompraResponseDto previsualizar(CompraRequestDto request);

    /** Rutina RegistrarVenta: valida y guarda compra, detalle y cronograma en una sola transacción. */
    CompraResponseDto registrar(CompraRequestDto request);

    List<CompraResponseDto> listarPorTienda(Integer idTienda);

    List<CompraResponseDto> listarPorCliente(Integer idCliente);

    CompraResponseDto obtener(Integer idCompra);
}
