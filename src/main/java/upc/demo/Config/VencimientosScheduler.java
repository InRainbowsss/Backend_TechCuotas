package upc.demo.Config;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import upc.demo.Service.EstadoCuentaService;

/**
 * Ejecuta fn_actualizar_vencimientos() de la BD al iniciar y todos los días a las 00:05,
 * para que cuotas, compras y estados de cuenta pasen a VENCIDO cuando corresponda.
 */
@Configuration
@EnableScheduling
public class VencimientosScheduler {

    @Autowired
    private EstadoCuentaService estadoCuentaService;

    @EventListener(ApplicationReadyEvent.class)
    public void alIniciar() {
        estadoCuentaService.actualizarVencimientos();
    }

    @Scheduled(cron = "0 5 0 * * *")
    public void diario() {
        estadoCuentaService.actualizarVencimientos();
    }
}
