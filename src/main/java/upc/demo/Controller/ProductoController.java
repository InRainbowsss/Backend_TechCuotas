package upc.demo.Controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import upc.demo.Dto.ProductoDto;
import upc.demo.Dto.EstadoRequestDto;
import upc.demo.Service.ProductoService;

import java.util.List;

@RestController
@RequestMapping("/upc/api/V1/productos")
public class ProductoController {

    @Autowired
    private ProductoService service;

    @GetMapping
    public ResponseEntity<List<ProductoDto>> listar(@RequestParam Integer idTienda, @RequestParam(required = false) Boolean soloActivos) {
        return ResponseEntity.ok(service.listar(idTienda, soloActivos));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ProductoDto> obtener(@PathVariable Integer id) {
        return ResponseEntity.ok(service.obtener(id));
    }

    @PostMapping
    public ResponseEntity<ProductoDto> crear(@RequestBody ProductoDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.crear(dto));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ProductoDto> actualizar(@PathVariable Integer id, @RequestBody ProductoDto dto) {
        return ResponseEntity.ok(service.actualizar(id, dto));
    }

    @PatchMapping("/{id}/estado")
    public ResponseEntity<ProductoDto> cambiarEstado(@PathVariable Integer id, @RequestBody EstadoRequestDto dto) {
        return ResponseEntity.ok(service.cambiarEstado(id, dto.getEstado()));
    }
}
