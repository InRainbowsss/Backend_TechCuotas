package upc.demo.Controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import upc.demo.Dto.DashboardTiendaDto;
import upc.demo.Dto.ResumenClienteDto;
import upc.demo.Service.DashboardService;

@RestController
@RequestMapping("/upc/api/V1/dashboard")
public class DashboardController {

    @Autowired
    private DashboardService dashboardService;

    @GetMapping("/tienda/{idTienda}")
    public ResponseEntity<DashboardTiendaDto> tienda(@PathVariable Integer idTienda) {
        return ResponseEntity.ok(dashboardService.tienda(idTienda));
    }

    @GetMapping("/cliente/{idCliente}")
    public ResponseEntity<ResumenClienteDto> cliente(@PathVariable Integer idCliente) {
        return ResponseEntity.ok(dashboardService.cliente(idCliente));
    }
}
