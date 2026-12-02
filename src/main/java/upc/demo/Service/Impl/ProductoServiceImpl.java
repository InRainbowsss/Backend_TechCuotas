package upc.demo.Service.Impl;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import upc.demo.Dto.ProductoDto;
import upc.demo.Entity.ProductoEntity;
import upc.demo.Entity.TiendaEntity;
import upc.demo.Exception.BusinessException;
import upc.demo.Exception.NotFoundException;
import upc.demo.Repository.ProductoRepository;
import upc.demo.Repository.TiendaRepository;
import upc.demo.Service.ProductoService;

import java.util.ArrayList;
import java.util.List;

@Service
public class ProductoServiceImpl implements ProductoService {

    @Autowired
    private ProductoRepository productoRepository;

    @Autowired
    private TiendaRepository tiendaRepository;

    @Override
    @Transactional(readOnly = true)
    public List<ProductoDto> listar(Integer idTienda, Boolean soloActivos) {
        Validar.requerido(idTienda, "idTienda");
        List<ProductoDto> lista = new ArrayList<>();
        for (ProductoEntity p : productoRepository.findByIdTiendaOrderByNombreAsc(idTienda)) {
            if (Boolean.TRUE.equals(soloActivos) && !Boolean.TRUE.equals(p.getEstado())) {
                continue;
            }
            lista.add(convertir(p));
        }
        return lista;
    }

    @Override
    @Transactional(readOnly = true)
    public ProductoDto obtener(Integer idProducto) {
        return convertir(buscar(idProducto));
    }

    @Override
    @Transactional
    public ProductoDto crear(ProductoDto dto) {
        Integer idTienda = Validar.requerido(dto.getIdTienda(), "tienda");
        TiendaEntity tienda = tiendaRepository.findById(idTienda)
                .orElseThrow(() -> new BusinessException("La tienda no existe."));
        if (!Boolean.TRUE.equals(tienda.getEstado())) {
            throw new BusinessException("La tienda está inactiva; no puede registrar productos.");
        }
        ProductoEntity p = new ProductoEntity();
        p.setIdTienda(idTienda);
        copiar(dto, p);
        if (productoRepository.existsByIdTiendaAndCodigo(idTienda, p.getCodigo())) {
            throw new BusinessException("Ya existe un producto con el código " + p.getCodigo() + " en esta tienda.");
        }
        p.setEstado(dto.getEstado() == null || dto.getEstado());
        return convertir(productoRepository.save(p));
    }

    @Override
    @Transactional
    public ProductoDto actualizar(Integer idProducto, ProductoDto dto) {
        ProductoEntity p = buscar(idProducto);
        String codigoAnterior = p.getCodigo();
        copiar(dto, p);
        if (!p.getCodigo().equals(codigoAnterior)
                && productoRepository.existsByIdTiendaAndCodigo(p.getIdTienda(), p.getCodigo())) {
            throw new BusinessException("Ya existe un producto con el código " + p.getCodigo() + " en esta tienda.");
        }
        if (dto.getEstado() != null) {
            p.setEstado(dto.getEstado());
        }
        return convertir(productoRepository.save(p));
    }

    @Override
    @Transactional
    public ProductoDto cambiarEstado(Integer idProducto, Boolean estado) {
        ProductoEntity p = buscar(idProducto);
        p.setEstado(Validar.requerido(estado, "estado"));
        return convertir(productoRepository.save(p));
    }

    private void copiar(ProductoDto dto, ProductoEntity p) {
        p.setCodigo(Validar.texto(dto.getCodigo(), "código", 30));
        p.setNombre(Validar.texto(dto.getNombre(), "nombre", 100));
        p.setProveedor(Validar.opcional(dto.getProveedor(), "proveedor", 150));
        p.setMarca(Validar.opcional(dto.getMarca(), "marca", 50));
        p.setDescripcion(Validar.texto(dto.getDescripcion(), "descripción", 255));
        p.setUnidadMedida(dto.getUnidadMedida() == null || dto.getUnidadMedida().isBlank()
                ? "UNIDAD" : Validar.texto(dto.getUnidadMedida(), "unidad de medida", 20).toUpperCase());
        p.setImagenUrl(Validar.opcional(dto.getImagenUrl(), "imagen", 500));
        p.setPrecioContado(Validar.positivo(dto.getPrecioContado(), "precio al contado").setScale(2, java.math.RoundingMode.HALF_UP));
        p.setPrecioCredito(Validar.positivo(dto.getPrecioCredito(), "precio de crédito").setScale(2, java.math.RoundingMode.HALF_UP));
        p.setPermiteFinMes(dto.getPermiteFinMes() == null || dto.getPermiteFinMes());
        p.setPermiteCuotas(dto.getPermiteCuotas() == null || dto.getPermiteCuotas());
        if (!p.getPermiteFinMes() && !p.getPermiteCuotas()) {
            throw new BusinessException("El producto debe permitir al menos una modalidad: FIN_DE_MES o CUOTAS.");
        }
    }

    private ProductoEntity buscar(Integer idProducto) {
        return productoRepository.findById(idProducto)
                .orElseThrow(() -> new NotFoundException("Producto " + idProducto + " no encontrado."));
    }

    private ProductoDto convertir(ProductoEntity p) {
        ProductoDto dto = new ProductoDto();
        dto.setIdProducto(p.getIdProducto());
        dto.setIdTienda(p.getIdTienda());
        dto.setCodigo(p.getCodigo());
        dto.setNombre(p.getNombre());
        dto.setProveedor(p.getProveedor());
        dto.setMarca(p.getMarca());
        dto.setDescripcion(p.getDescripcion());
        dto.setUnidadMedida(p.getUnidadMedida());
        dto.setImagenUrl(p.getImagenUrl());
        dto.setPrecioContado(p.getPrecioContado());
        dto.setPrecioCredito(p.getPrecioCredito());
        dto.setPermiteFinMes(p.getPermiteFinMes());
        dto.setPermiteCuotas(p.getPermiteCuotas());
        dto.setEstado(p.getEstado());
        dto.setFechaRegistro(p.getFechaRegistro());
        return dto;
    }
}
