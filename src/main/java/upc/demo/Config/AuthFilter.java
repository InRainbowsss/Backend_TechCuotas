package upc.demo.Config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Filtro de autenticación y autorización por roles (RBAC) sobre /upc/api/V1/**.
 * Valida el JWT Bearer emitido en /auth/login y verifica pertenencia de tienda/cliente.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class AuthFilter extends OncePerRequestFilter {

    private static final String API_PREFIX = "/upc/api/V1";

    @Autowired
    private JwtService jwtService;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        if (!path.startsWith(API_PREFIX)) {
            return true;
        }
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        return path.equals(API_PREFIX + "/auth/login");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String authHeader = request.getHeader("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            rechazar(request, response, HttpServletResponse.SC_UNAUTHORIZED,
                    "Sesión requerida. Inicie sesión para acceder a este recurso.");
            return;
        }

        JwtService.Claims claims = jwtService.verificarToken(authHeader.substring(7).trim());
        if (claims == null) {
            rechazar(request, response, HttpServletResponse.SC_UNAUTHORIZED,
                    "Token inválido o expirado. Vuelva a iniciar sesión.");
            return;
        }

        String path = request.getRequestURI().substring(API_PREFIX.length());
        String method = request.getMethod().toUpperCase();

        if (!autorizado(claims, method, path, request)) {
            rechazar(request, response, HttpServletResponse.SC_FORBIDDEN,
                    "No tiene permisos para realizar esta operación.");
            return;
        }

        request.setAttribute("authClaims", claims);
        chain.doFilter(request, response);
    }

    private boolean autorizado(JwtService.Claims c, String method, String path, HttpServletRequest req) {
        String rol = c.rol();

        // Simulador/calculadora disponible para todos los usuarios autenticados
        if (path.startsWith("/calculadora")) {
            return true;
        }

        // Gestión global de tiendas, usuarios y roles: solo ADMIN_SISTEMA
        if (path.startsWith("/tiendas") || path.startsWith("/usuarios") || path.equals("/roles")) {
            return "ADMIN_SISTEMA".equals(rol);
        }

        // Dashboard de tienda: solo ADMIN_TIENDA (y de su propia tienda)
        if (path.startsWith("/dashboard/tienda/")) {
            if (!"ADMIN_TIENDA".equals(rol)) return false;
            Integer idTiendaPath = extraerIdFinal(path, "/dashboard/tienda/");
            return idTiendaPath != null && idTiendaPath.equals(c.idTienda());
        }

        // Dashboard de cliente: ADMIN_TIENDA o el propio CLIENTE
        if (path.startsWith("/dashboard/cliente/")) {
            if ("ADMIN_TIENDA".equals(rol)) return true;
            if ("CLIENTE".equals(rol)) {
                Integer idClientePath = extraerIdFinal(path, "/dashboard/cliente/");
                return idClientePath != null && c.clientes().contains(idClientePath);
            }
            return false;
        }

        // Clientes y productos: solo ADMIN_TIENDA (validando idTienda si viene en query)
        if (path.startsWith("/clientes") || path.startsWith("/productos")) {
            if (!"ADMIN_TIENDA".equals(rol)) return false;
            return coincideTiendaQuery(req, c.idTienda());
        }

        // Compras, estados de cuenta y pagos
        if (path.startsWith("/compras") || path.startsWith("/estados-cuenta") || path.startsWith("/pagos")) {
            if ("ADMIN_TIENDA".equals(rol)) {
                return coincideTiendaQuery(req, c.idTienda());
            }
            if ("CLIENTE".equals(rol)) {
                // El cliente solo puede consultar (GET) sus propios registros
                if (!"GET".equals(method)) return false;
                if (req.getParameter("idTienda") != null) return false;
                String idCliParam = req.getParameter("idCliente");
                if (idCliParam != null) {
                    Integer idCli = parsearEntero(idCliParam);
                    return idCli != null && c.clientes().contains(idCli);
                }
                // Consultas por ID puntual (ej. /compras/{id}, /estados-cuenta/{id}, /pagos/{id})
                return true;
            }
            return false;
        }

        return false;
    }

    private boolean coincideTiendaQuery(HttpServletRequest req, Integer idTiendaToken) {
        String idTiendaParam = req.getParameter("idTienda");
        if (idTiendaParam == null) {
            return true;
        }
        Integer idTienda = parsearEntero(idTiendaParam);
        return idTienda != null && idTienda.equals(idTiendaToken);
    }

    private static Integer extraerIdFinal(String path, String prefijo) {
        String resto = path.substring(prefijo.length());
        int slash = resto.indexOf('/');
        String segmento = slash >= 0 ? resto.substring(0, slash) : resto;
        return parsearEntero(segmento);
    }

    private static Integer parsearEntero(String s) {
        try {
            return Integer.valueOf(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private void rechazar(HttpServletRequest req, HttpServletResponse res, int status, String mensaje)
            throws IOException {
        String origin = req.getHeader("Origin");
        if (origin != null && !origin.isBlank()) {
            res.setHeader("Access-Control-Allow-Origin", origin);
            res.setHeader("Vary", "Origin");
        }
        res.setStatus(status);
        res.setContentType("application/json");
        res.setCharacterEncoding(StandardCharsets.UTF_8.name());
        res.getWriter().write("{\"mensaje\":\"" + mensaje.replace("\"", "\\\"") + "\"}");
    }
}
