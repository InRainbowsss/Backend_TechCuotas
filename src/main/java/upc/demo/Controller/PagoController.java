package upc.demo.Controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import upc.demo.Dto.HistorialPagoView;
import upc.demo.Dto.PagoRequestDto;
import upc.demo.Dto.PagoResponseDto;
import upc.demo.Exception.BusinessException;
import upc.demo.Service.PagoService;

import java.util.List;

@RestController
@RequestMapping("/upc/api/V1/pagos")
public class PagoController {

    @Autowired
    private PagoService pagoService;

    @PostMapping
    public ResponseEntity<PagoResponseDto> registrar(@RequestBody PagoRequestDto request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(pagoService.registrar(request));
    }

    /** Historial por tienda (?idTienda=1) o por cliente (?idCliente=1). */
    @GetMapping
    public ResponseEntity<List<HistorialPagoView>> historial(@RequestParam(required = false) Integer idTienda,
                                                             @RequestParam(required = false) Integer idCliente) {
        if (idCliente != null) {
            return ResponseEntity.ok(pagoService.historialCliente(idCliente));
        }
        if (idTienda != null) {
            return ResponseEntity.ok(pagoService.historialTienda(idTienda));
        }
        throw new BusinessException("Indique idTienda o idCliente.");
    }

    @GetMapping("/{id}")
    public ResponseEntity<PagoResponseDto> obtener(@PathVariable Integer id) {
        return ResponseEntity.ok(pagoService.obtener(id));
    }
}
