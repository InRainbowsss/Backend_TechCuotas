package upc.demo.Controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import upc.demo.Dto.ClienteCreditoDto;
import upc.demo.Dto.EstadoRequestDto;
import upc.demo.Service.ClienteService;

import java.util.List;

@RestController
@RequestMapping("/upc/api/V1/clientes")
public class ClienteController {

    @Autowired
    private ClienteService service;

    @GetMapping
    public ResponseEntity<List<ClienteCreditoDto>> listar(@RequestParam Integer idTienda) {
        return ResponseEntity.ok(service.listar(idTienda));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ClienteCreditoDto> obtener(@PathVariable Integer id) {
        return ResponseEntity.ok(service.obtener(id));
    }

    @PostMapping
    public ResponseEntity<ClienteCreditoDto> crear(@RequestBody ClienteCreditoDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.crear(dto));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ClienteCreditoDto> actualizar(@PathVariable Integer id, @RequestBody ClienteCreditoDto dto) {
        return ResponseEntity.ok(service.actualizar(id, dto));
    }

    @PatchMapping("/{id}/estado")
    public ResponseEntity<ClienteCreditoDto> cambiarEstado(@PathVariable Integer id, @RequestBody EstadoRequestDto dto) {
        return ResponseEntity.ok(service.cambiarEstado(id, dto.getEstado()));
    }
}
