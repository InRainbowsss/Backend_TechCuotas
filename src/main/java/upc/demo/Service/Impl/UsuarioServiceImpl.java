package upc.demo.Service.Impl;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import upc.demo.Config.PasswordHasher;
import upc.demo.Dto.UsuarioDto;
import upc.demo.Entity.RolEntity;
import upc.demo.Entity.UsuarioEntity;
import upc.demo.Exception.BusinessException;
import upc.demo.Exception.NotFoundException;
import upc.demo.Repository.RolRepository;
import upc.demo.Repository.UsuarioRepository;
import upc.demo.Service.UsuarioService;

import java.util.ArrayList;
import java.util.List;

@Service
public class UsuarioServiceImpl implements UsuarioService {

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private RolRepository rolRepository;

    @Override
    @Transactional(readOnly = true)
    public List<UsuarioDto> listar(String rol) {
        List<UsuarioEntity> usuarios;
        if (rol == null || rol.isBlank()) {
            usuarios = usuarioRepository.findAllByOrderByIdUsuarioAsc();
        } else {
            RolEntity r = rolRepository.findByNombre(rol.trim().toUpperCase())
                    .orElseThrow(() -> new BusinessException("Rol no válido: " + rol));
            usuarios = usuarioRepository.findByIdRol(r.getIdRol());
        }
        List<UsuarioDto> lista = new ArrayList<>();
        for (UsuarioEntity u : usuarios) {
            lista.add(convertir(u));
        }
        return lista;
    }

    @Override
    @Transactional(readOnly = true)
    public UsuarioDto obtener(Integer idUsuario) {
        return convertir(buscar(idUsuario));
    }

    @Override
    @Transactional
    public UsuarioDto crear(UsuarioDto dto) {
        UsuarioEntity u = new UsuarioEntity();
        u.setUsername(Validar.texto(dto.getUsername(), "username", 50));
        u.setEmail(Validar.email(dto.getEmail()));
        u.setNombresCompletos(Validar.texto(dto.getNombresCompletos(), "nombres completos", 150));
        u.setIdRol(idRol(dto.getRol()));
        u.setPasswordHash(PasswordHasher.hash(validarPassword(dto.getPassword())));
        u.setEstado(dto.getEstado() == null || dto.getEstado());

        if (usuarioRepository.existsByUsername(u.getUsername())) {
            throw new BusinessException("El nombre de usuario ya está registrado.");
        }
        if (usuarioRepository.existsByEmail(u.getEmail())) {
            throw new BusinessException("El email ya está registrado.");
        }
        return convertir(usuarioRepository.save(u));
    }

    @Override
    @Transactional
    public UsuarioDto actualizar(Integer idUsuario, UsuarioDto dto) {
        UsuarioEntity u = buscar(idUsuario);
        String email = Validar.email(dto.getEmail());
        if (!email.equalsIgnoreCase(u.getEmail()) && usuarioRepository.existsByEmail(email)) {
            throw new BusinessException("El email ya está registrado.");
        }
        u.setEmail(email);
        u.setNombresCompletos(Validar.texto(dto.getNombresCompletos(), "nombres completos", 150));
        if (dto.getRol() != null && !dto.getRol().isBlank()) {
            u.setIdRol(idRol(dto.getRol()));
        }
        if (dto.getEstado() != null) {
            u.setEstado(dto.getEstado());
        }
        return convertir(usuarioRepository.save(u));
    }

    @Override
    @Transactional
    public UsuarioDto cambiarEstado(Integer idUsuario, Boolean estado) {
        UsuarioEntity u = buscar(idUsuario);
        u.setEstado(Validar.requerido(estado, "estado"));
        return convertir(usuarioRepository.save(u));
    }

    @Override
    @Transactional
    public void cambiarPassword(Integer idUsuario, String passwordNueva) {
        UsuarioEntity u = buscar(idUsuario);
        u.setPasswordHash(PasswordHasher.hash(validarPassword(passwordNueva)));
        usuarioRepository.save(u);
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> listarRoles() {
        List<String> roles = new ArrayList<>();
        for (RolEntity r : rolRepository.findAll()) {
            roles.add(r.getNombre());
        }
        return roles;
    }

    private UsuarioEntity buscar(Integer idUsuario) {
        return usuarioRepository.findById(idUsuario)
                .orElseThrow(() -> new NotFoundException("Usuario " + idUsuario + " no encontrado."));
    }

    private Integer idRol(String rol) {
        String nombre = Validar.texto(rol, "rol", 30).toUpperCase();
        return rolRepository.findByNombre(nombre)
                .orElseThrow(() -> new BusinessException("Rol no válido: " + rol))
                .getIdRol();
    }

    private String validarPassword(String password) {
        if (password == null || password.length() < 6) {
            throw new BusinessException("La contraseña debe tener al menos 6 caracteres.");
        }
        return password;
    }

    private UsuarioDto convertir(UsuarioEntity u) {
        UsuarioDto dto = new UsuarioDto();
        dto.setIdUsuario(u.getIdUsuario());
        dto.setUsername(u.getUsername());
        dto.setEmail(u.getEmail());
        dto.setNombresCompletos(u.getNombresCompletos());
        dto.setRol(rolRepository.findById(u.getIdRol()).map(RolEntity::getNombre).orElse(null));
        dto.setEstado(u.getEstado());
        dto.setFechaCreacion(u.getFechaCreacion());
        return dto;   // la contraseña nunca se devuelve
    }
}
