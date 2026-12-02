package upc.demo.Service;

import upc.demo.Dto.TiendaDto;

import java.util.List;

public interface TiendaService {

    List<TiendaDto> listar(Integer idUsuarioAdmin);

    TiendaDto obtener(Integer idTienda);

    TiendaDto crear(TiendaDto dto);

    TiendaDto actualizar(Integer idTienda, TiendaDto dto);

    TiendaDto cambiarEstado(Integer idTienda, Boolean estado);
}
