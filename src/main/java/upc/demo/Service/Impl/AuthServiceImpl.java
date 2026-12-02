package upc.demo.Service.Impl;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import upc.demo.Config.JwtService;
import upc.demo.Config.PasswordHasher;
import upc.demo.Dto.ClienteTiendaDto;
import upc.demo.Dto.LoginRequestDto;
import upc.demo.Dto.LoginResponseDto;
import upc.demo.Entity.ClienteCreditoEntity;
import upc.demo.Entity.RolEntity;
import upc.demo.Entity.TiendaEntity;
import upc.demo.Entity.UsuarioEntity;
import upc.demo.Exception.BusinessException;
import upc.demo.Repository.ClienteCreditoRepository;
import upc.demo.Repository.RolRepository;
import upc.demo.Repository.TiendaRepository;
import upc.demo.Repository.UsuarioRepository;
import upc.demo.Service.AuthService;

import java.util.List;

@Service
public class AuthServiceImpl implements AuthService {

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private RolRepository rolRepository;

    @Autowired
    private TiendaRepository tiendaRepository;

    @Autowired
    private ClienteCreditoRepository clienteRepository;

    @Autowired
    private JwtService jwtService;

    @Override
    @Transactional(readOnly = true)
    public LoginResponseDto login(LoginRequestDto request) {
        if (request == null || request.getUsername() == null || request.getUsername().isBlank()
                || request.getPassword() == null || request.getPassword().isEmpty()) {
            throw new BusinessException("Ingrese su usuario y contraseña.");
        }

        UsuarioEntity usuario = usuarioRepository.findByUsername(request.getUsername().trim()).orElse(null);

        // Mismo mensaje para usuario inexistente o contraseña errada (no revela cuál falló).
        if (usuario == null || !PasswordHasher.verificar(request.getPassword(), usuario.getPasswordHash())) {
            throw new BusinessException("Usuario o contraseña incorrectos.");
        }
        if (!Boolean.TRUE.equals(usuario.getEstado())) {
            throw new BusinessException("La cuenta se encuentra inactiva. Comuníquese con el administrador.");
        }

        String rol = rolRepository.findById(usuario.getIdRol()).map(RolEntity::getNombre).orElse("");

        LoginResponseDto respuesta = new LoginResponseDto();
        respuesta.setIdUsuario(usuario.getIdUsuario());
        respuesta.setUsername(usuario.getUsername());
        respuesta.setNombresCompletos(usuario.getNombresCompletos());
        respuesta.setEmail(usuario.getEmail());
        respuesta.setRol(rol);

        if ("ADMIN_TIENDA".equals(rol)) {
            List<TiendaEntity> tiendas = tiendaRepository.findByIdUsuarioAdmin(usuario.getIdUsuario());
            TiendaEntity tienda = tiendas.stream().filter(t -> Boolean.TRUE.equals(t.getEstado())).findFirst()
                    .orElseThrow(() -> new BusinessException("No tiene una tienda activa asignada."));
            respuesta.setIdTienda(tienda.getIdTienda());
            respuesta.setNombreTienda(tienda.getNombreComercial());
        }

        if ("CLIENTE".equals(rol)) {
            for (ClienteCreditoEntity c : clienteRepository.findByIdUsuario(usuario.getIdUsuario())) {
                String nombreTienda = tiendaRepository.findById(c.getIdTienda())
                        .map(TiendaEntity::getNombreComercial).orElse("");
                respuesta.getClientes().add(new ClienteTiendaDto(c.getIdCliente(), c.getIdTienda(), nombreTienda));
            }
        }
        List<Integer> idsClientes = respuesta.getClientes().stream()
                .map(ClienteTiendaDto::getIdCliente)
                .toList();
        respuesta.setToken(jwtService.generarToken(
                usuario.getIdUsuario(),
                usuario.getUsername(),
                rol,
                respuesta.getIdTienda(),
                idsClientes));
        return respuesta;
    }
}
