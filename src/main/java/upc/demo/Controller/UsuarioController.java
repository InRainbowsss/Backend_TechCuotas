package upc.demo.Controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import upc.demo.Dto.EstadoRequestDto;
import upc.demo.Dto.MensajeDto;
import upc.demo.Dto.PasswordRequestDto;
import upc.demo.Dto.UsuarioDto;
import upc.demo.Service.UsuarioService;

import java.util.List;

@RestController
@RequestMapping("/upc/api/V1")
public class UsuarioController {

    @Autowired
    private UsuarioService usuarioService;

    @GetMapping("/usuarios")
    public ResponseEntity<List<UsuarioDto>> listar(@RequestParam(required = false) String rol) {
        return ResponseEntity.ok(usuarioService.listar(rol));
    }

    @GetMapping("/usuarios/{id}")
    public ResponseEntity<UsuarioDto> obtener(@PathVariable Integer id) {
        return ResponseEntity.ok(usuarioService.obtener(id));
    }

    @PostMapping("/usuarios")
    public ResponseEntity<UsuarioDto> crear(@RequestBody UsuarioDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(usuarioService.crear(dto));
    }

    @PutMapping("/usuarios/{id}")
    public ResponseEntity<UsuarioDto> actualizar(@PathVariable Integer id, @RequestBody UsuarioDto dto) {
        return ResponseEntity.ok(usuarioService.actualizar(id, dto));
    }

    @PatchMapping("/usuarios/{id}/estado")
    public ResponseEntity<UsuarioDto> cambiarEstado(@PathVariable Integer id, @RequestBody EstadoRequestDto dto) {
        return ResponseEntity.ok(usuarioService.cambiarEstado(id, dto.getEstado()));
    }

    @PatchMapping("/usuarios/{id}/password")
    public ResponseEntity<MensajeDto> cambiarPassword(@PathVariable Integer id, @RequestBody PasswordRequestDto dto) {
        usuarioService.cambiarPassword(id, dto.getPasswordNueva());
        return ResponseEntity.ok(new MensajeDto("Contraseña actualizada."));
    }

    @GetMapping("/roles")
    public ResponseEntity<List<String>> roles() {
        return ResponseEntity.ok(usuarioService.listarRoles());
    }
}
