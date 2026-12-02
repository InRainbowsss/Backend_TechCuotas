package upc.demo.Service;

import upc.demo.Dto.ClienteCreditoDto;

import java.util.List;

public interface ClienteService {

    List<ClienteCreditoDto> listar(Integer idTienda);

    ClienteCreditoDto obtener(Integer idCliente);

    ClienteCreditoDto crear(ClienteCreditoDto dto);

    ClienteCreditoDto actualizar(Integer idCliente, ClienteCreditoDto dto);

    ClienteCreditoDto cambiarEstado(Integer idCliente, Boolean estado);
}
