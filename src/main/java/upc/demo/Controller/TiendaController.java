package upc.demo.Controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import upc.demo.Dto.TiendaDto;
import upc.demo.Dto.EstadoRequestDto;
import upc.demo.Service.TiendaService;

import java.util.List;

@RestController
@RequestMapping("/upc/api/V1/tiendas")
public class TiendaController {

    @Autowired
    private TiendaService service;

    @GetMapping
    public ResponseEntity<List<TiendaDto>> listar(@RequestParam(required = false) Integer idUsuarioAdmin) {
        return ResponseEntity.ok(service.listar(idUsuarioAdmin));
    }

    @GetMapping("/{id}")
    public ResponseEntity<TiendaDto> obtener(@PathVariable Integer id) {
        return ResponseEntity.ok(service.obtener(id));
    }

    @PostMapping
    public ResponseEntity<TiendaDto> crear(@RequestBody TiendaDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.crear(dto));
    }

    @PutMapping("/{id}")
    public ResponseEntity<TiendaDto> actualizar(@PathVariable Integer id, @RequestBody TiendaDto dto) {
        return ResponseEntity.ok(service.actualizar(id, dto));
    }

    @PatchMapping("/{id}/estado")
    public ResponseEntity<TiendaDto> cambiarEstado(@PathVariable Integer id, @RequestBody EstadoRequestDto dto) {
        return ResponseEntity.ok(service.cambiarEstado(id, dto.getEstado()));
    }
}
