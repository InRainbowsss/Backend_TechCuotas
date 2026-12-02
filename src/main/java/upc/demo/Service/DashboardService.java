package upc.demo.Service;

import upc.demo.Dto.DashboardTiendaDto;
import upc.demo.Dto.ResumenClienteDto;

public interface DashboardService {

    DashboardTiendaDto tienda(Integer idTienda);

    ResumenClienteDto cliente(Integer idCliente);
}
