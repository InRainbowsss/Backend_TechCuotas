package upc.demo.Controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import upc.demo.Dto.CalculadoraRequestDto;
import upc.demo.Dto.CalculadoraResponseDto;
import upc.demo.Dto.ConversionTasaRequestDto;
import upc.demo.Dto.ConversionTasaResponseDto;
import upc.demo.Service.CalculadoraService;

@RestController
@RequestMapping("/upc/api/V1/calculadora")
public class CalculadoraController {

    @Autowired
    private CalculadoraService calculadoraService;

    /** Resuelve un problema del método francés paso a paso (no guarda en la BD). */
    @PostMapping("/simular")
    public ResponseEntity<CalculadoraResponseDto> simular(@RequestBody CalculadoraRequestDto request) {
        return ResponseEntity.ok(calculadoraService.simular(request));
    }

    @PostMapping("/convertir-tasa")
    public ResponseEntity<ConversionTasaResponseDto> convertirTasa(@RequestBody ConversionTasaRequestDto request) {
        return ResponseEntity.ok(calculadoraService.convertirTasa(request));
    }
}
