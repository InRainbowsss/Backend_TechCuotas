package upc.demo.Config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import upc.demo.Entity.RolEntity;
import upc.demo.Entity.UsuarioEntity;
import upc.demo.Repository.RolRepository;
import upc.demo.Repository.UsuarioRepository;

/**
 * Al iniciar:
 * 1) Los usuarios de prueba con password_hash "HASH_PRUEBA_XXXX" reciben un hash real
 *    con la contraseña "xxxx" (ej.: HASH_PRUEBA_ADMIN123 -> admin123).
 * 2) Si no existe ningún ADMIN_SISTEMA, crea admin_sistema / admin123.
 * Se desactiva con techcuotas.demo.inicializar=false en application.properties.
 */
@Component
public class DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private RolRepository rolRepository;

    @Value("${techcuotas.demo.inicializar:true}")
    private boolean inicializar;

    @Override
    @Transactional
    public void run(String... args) {
        if (!inicializar) {
            return;
        }
        for (UsuarioEntity u : usuarioRepository.findAll()) {
            String hash = u.getPasswordHash();
            if (hash != null && hash.startsWith("HASH_PRUEBA_")) {
                String clave = hash.substring("HASH_PRUEBA_".length()).toLowerCase();
                u.setPasswordHash(PasswordHasher.hash(clave));
                usuarioRepository.save(u);
                log.info("Usuario de prueba '{}' listo con contraseña '{}'", u.getUsername(), clave);
            }
        }

        RolEntity rolAdmin = rolRepository.findByNombre("ADMIN_SISTEMA").orElse(null);
        if (rolAdmin != null && usuarioRepository.findByIdRol(rolAdmin.getIdRol()).isEmpty()
                && !usuarioRepository.existsByUsername("admin_sistema")) {
            UsuarioEntity admin = new UsuarioEntity();
            admin.setUsername("admin_sistema");
            admin.setEmail("admin.sistema@techcuotas.com");
            admin.setNombresCompletos("Administrador del Sistema");
            admin.setPasswordHash(PasswordHasher.hash("admin123"));
            admin.setIdRol(rolAdmin.getIdRol());
            admin.setEstado(true);
            usuarioRepository.save(admin);
            log.info("Usuario 'admin_sistema' creado con contraseña 'admin123'");
        }
    }
}
