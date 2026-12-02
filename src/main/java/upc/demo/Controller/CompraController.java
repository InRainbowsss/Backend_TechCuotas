package upc.demo.Controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import upc.demo.Dto.CompraRequestDto;
import upc.demo.Dto.CompraResponseDto;
import upc.demo.Exception.BusinessException;
import upc.demo.Service.CompraService;

import java.util.List;

@RestController
@RequestMapping("/upc/api/V1/compras")
public class CompraController {

    @Autowired
    private CompraService compraService;

    /** Calcula ciclo, capitalización y cronograma SIN guardar (botón "Calcular"). */
    @PostMapping("/previsualizar")
    public ResponseEntity<CompraResponseDto> previsualizar(@RequestBody CompraRequestDto request) {
        return ResponseEntity.ok(compraService.previsualizar(request));
    }

    @PostMapping
    public ResponseEntity<CompraResponseDto> registrar(@RequestBody CompraRequestDto request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(compraService.registrar(request));
    }

    /** Lista por tienda (?idTienda=1) o por cliente (?idCliente=1). */
    @GetMapping
    public ResponseEntity<List<CompraResponseDto>> listar(@RequestParam(required = false) Integer idTienda,
                                                          @RequestParam(required = false) Integer idCliente) {
        if (idCliente != null) {
            return ResponseEntity.ok(compraService.listarPorCliente(idCliente));
        }
        if (idTienda != null) {
            return ResponseEntity.ok(compraService.listarPorTienda(idTienda));
        }
        throw new BusinessException("Indique idTienda o idCliente.");
    }

    @GetMapping("/{id}")
    public ResponseEntity<CompraResponseDto> obtener(@PathVariable Integer id) {
        return ResponseEntity.ok(compraService.obtener(id));
    }
}
