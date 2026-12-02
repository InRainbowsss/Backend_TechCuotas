package upc.demo.Service;

import upc.demo.Dto.UsuarioDto;

import java.util.List;

public interface UsuarioService {

    List<UsuarioDto> listar(String rol);

    UsuarioDto obtener(Integer idUsuario);

    UsuarioDto crear(UsuarioDto dto);

    UsuarioDto actualizar(Integer idUsuario, UsuarioDto dto);

    UsuarioDto cambiarEstado(Integer idUsuario, Boolean estado);

    void cambiarPassword(Integer idUsuario, String passwordNueva);

    List<String> listarRoles();
}
