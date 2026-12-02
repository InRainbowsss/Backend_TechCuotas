package upc.demo.Service.Impl;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import upc.demo.Dto.TiendaDto;
import upc.demo.Entity.RolEntity;
import upc.demo.Entity.TiendaEntity;
import upc.demo.Entity.UsuarioEntity;
import upc.demo.Exception.BusinessException;
import upc.demo.Exception.NotFoundException;
import upc.demo.Repository.RolRepository;
import upc.demo.Repository.TiendaRepository;
import upc.demo.Repository.UsuarioRepository;
import upc.demo.Service.TiendaService;

import java.util.ArrayList;
import java.util.List;

@Service
public class TiendaServiceImpl implements TiendaService {

    @Autowired
    private TiendaRepository tiendaRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private RolRepository rolRepository;

    @Override
    @Transactional(readOnly = true)
    public List<TiendaDto> listar(Integer idUsuarioAdmin) {
        List<TiendaEntity> tiendas = idUsuarioAdmin == null
                ? tiendaRepository.findAllByOrderByIdTiendaAsc()
                : tiendaRepository.findByIdUsuarioAdmin(idUsuarioAdmin);
        List<TiendaDto> lista = new ArrayList<>();
        for (TiendaEntity t : tiendas) {
            lista.add(convertir(t));
        }
        return lista;
    }

    @Override
    @Transactional(readOnly = true)
    public TiendaDto obtener(Integer idTienda) {
        return convertir(buscar(idTienda));
    }

    @Override
    @Transactional
    public TiendaDto crear(TiendaDto dto) {
        TiendaEntity t = new TiendaEntity();
        copiar(dto, t);
        if (tiendaRepository.existsByRuc(t.getRuc())) {
            throw new BusinessException("Ya existe una tienda con el RUC " + t.getRuc() + ".");
        }
        t.setEstado(dto.getEstado() == null || dto.getEstado());
        return convertir(tiendaRepository.save(t));
    }

    @Override
    @Transactional
    public TiendaDto actualizar(Integer idTienda, TiendaDto dto) {
        TiendaEntity t = buscar(idTienda);
        String rucAnterior = t.getRuc();
        copiar(dto, t);
        if (!t.getRuc().equals(rucAnterior) && tiendaRepository.existsByRuc(t.getRuc())) {
            throw new BusinessException("Ya existe una tienda con el RUC " + t.getRuc() + ".");
        }
        if (dto.getEstado() != null) {
            t.setEstado(dto.getEstado());
        }
        return convertir(tiendaRepository.save(t));
    }

    @Override
    @Transactional
    public TiendaDto cambiarEstado(Integer idTienda, Boolean estado) {
        TiendaEntity t = buscar(idTienda);
        t.setEstado(Validar.requerido(estado, "estado"));
        return convertir(tiendaRepository.save(t));
    }

    private void copiar(TiendaDto dto, TiendaEntity t) {
        t.setRuc(Validar.digitos(dto.getRuc(), "RUC", 11));
        t.setRazonSocial(Validar.texto(dto.getRazonSocial(), "razón social", 150));
        t.setNombreComercial(Validar.texto(dto.getNombreComercial(), "nombre comercial", 100));
        t.setGiroNegocio(Validar.texto(dto.getGiroNegocio(), "giro del negocio", 50));
        t.setDireccion(Validar.texto(dto.getDireccion(), "dirección", 200));
        t.setTelefono(Validar.opcional(dto.getTelefono(), "teléfono", 20));

        // El administrador debe ser un usuario activo con rol ADMIN_TIENDA.
        Integer idAdmin = Validar.requerido(dto.getIdUsuarioAdmin(), "administrador de la tienda");
        UsuarioEntity admin = usuarioRepository.findById(idAdmin)
                .orElseThrow(() -> new BusinessException("El administrador indicado no existe."));
        String rol = rolRepository.findById(admin.getIdRol()).map(RolEntity::getNombre).orElse("");
        if (!"ADMIN_TIENDA".equals(rol) || !Boolean.TRUE.equals(admin.getEstado())) {
            throw new BusinessException("El administrador debe ser un usuario activo con rol ADMIN_TIENDA.");
        }
        t.setIdUsuarioAdmin(idAdmin);
    }

    private TiendaEntity buscar(Integer idTienda) {
        return tiendaRepository.findById(idTienda)
                .orElseThrow(() -> new NotFoundException("Tienda " + idTienda + " no encontrada."));
    }

    private TiendaDto convertir(TiendaEntity t) {
        TiendaDto dto = new TiendaDto();
        dto.setIdTienda(t.getIdTienda());
        dto.setRuc(t.getRuc());
        dto.setRazonSocial(t.getRazonSocial());
        dto.setNombreComercial(t.getNombreComercial());
        dto.setGiroNegocio(t.getGiroNegocio());
        dto.setDireccion(t.getDireccion());
        dto.setTelefono(t.getTelefono());
        dto.setIdUsuarioAdmin(t.getIdUsuarioAdmin());
        dto.setNombreAdmin(usuarioRepository.findById(t.getIdUsuarioAdmin())
                .map(UsuarioEntity::getNombresCompletos).orElse(null));
        dto.setEstado(t.getEstado());
        dto.setFechaRegistro(t.getFechaRegistro());
        return dto;
    }
}
