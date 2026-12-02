package upc.demo.Service;

import upc.demo.Dto.ProductoDto;

import java.util.List;

public interface ProductoService {

    List<ProductoDto> listar(Integer idTienda, Boolean soloActivos);

    ProductoDto obtener(Integer idProducto);

    ProductoDto crear(ProductoDto dto);

    ProductoDto actualizar(Integer idProducto, ProductoDto dto);

    ProductoDto cambiarEstado(Integer idProducto, Boolean estado);
}
