package upc.demo.Service;

import upc.demo.Dto.CalculadoraRequestDto;
import upc.demo.Dto.CalculadoraResponseDto;
import upc.demo.Dto.ConversionTasaRequestDto;
import upc.demo.Dto.ConversionTasaResponseDto;

/**
 * Simulador del método francés: resuelve un problema completo sin guardar nada en la BD.
 */
public interface CalculadoraService {

    CalculadoraResponseDto simular(CalculadoraRequestDto request);

    ConversionTasaResponseDto convertirTasa(ConversionTasaRequestDto request);
}
