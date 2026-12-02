package upc.demo.Controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.format.annotation.DateTimeFormat;
import upc.demo.Dto.EstadoCuentaDto;
import upc.demo.Dto.GenerarCorteRequestDto;
import upc.demo.Dto.GenerarPendientesRequestDto;
import upc.demo.Dto.LiquidacionPagoDto;
import upc.demo.Exception.BusinessException;
import upc.demo.Service.EstadoCuentaService;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/upc/api/V1/estados-cuenta")
public class EstadoCuentaController {

    @Autowired
    private EstadoCuentaService estadoCuentaService;

    @PostMapping("/generar")
    public ResponseEntity<EstadoCuentaDto> generar(@RequestBody GenerarCorteRequestDto request) {
        return ResponseEntity.ok(estadoCuentaService.generarCorte(request));
    }

    @PostMapping("/generar-pendientes")
    public ResponseEntity<List<EstadoCuentaDto>> generarPendientes(@RequestBody GenerarPendientesRequestDto request) {
        return ResponseEntity.ok(estadoCuentaService.generarPendientes(request));
    }

    @GetMapping
    public ResponseEntity<List<EstadoCuentaDto>> listar(@RequestParam(required = false) Integer idTienda,
                                                        @RequestParam(required = false) Integer idCliente) {
        if (idCliente != null) {
            return ResponseEntity.ok(estadoCuentaService.listarPorCliente(idCliente));
        }
        if (idTienda != null) {
            return ResponseEntity.ok(estadoCuentaService.listarPorTienda(idTienda));
        }
        throw new BusinessException("Indique idTienda o idCliente.");
    }

    /** Detalle con la mora calculada a la fecha de consulta (por defecto, hoy). */
    @GetMapping("/{id}")
    public ResponseEntity<EstadoCuentaDto> obtener(@PathVariable Integer id,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaConsulta) {
        return ResponseEntity.ok(estadoCuentaService.obtener(id, fechaConsulta));
    }

    /** Total exacto a pagar en una fecha, con la distribución por prelación. */
    @GetMapping("/{id}/liquidacion")
    public ResponseEntity<LiquidacionPagoDto> liquidar(@PathVariable Integer id,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime fechaPagoReal) {
        return ResponseEntity.ok(estadoCuentaService.liquidar(id, fechaPagoReal));
    }
}
