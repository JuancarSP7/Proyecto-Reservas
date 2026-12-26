package com.portfolio.reservas.scheduler;

import com.portfolio.reservas.service.GeneradorFranjasService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.ZoneId;

/**
 * Tarea programada que crea las franjas automáticamente, sin que nadie tenga que hacerlo.
 *
 * Se ejecuta en dos momentos:
 *   1. Cada noche a las 00:05 → crea las franjas del DÍA SIGUIENTE. Así, cuando a las
 *      8:00 se abran las reservas para mañana (RN-03), ya estarán creadas.
 *   2. Al arrancar la aplicación → crea las de HOY y MAÑANA, por si la aplicación
 *      estaba apagada a medianoche (y, en desarrollo, para tener siempre franjas).
 *
 * Ejecutarla varias veces es seguro: si un día ya tiene franjas, el generador no hace nada.
 *
 * @Component → Spring crea un objeto de esta clase al arrancar (como con @Service).
 *
 * @EnableScheduling → activa las tareas programadas (@Scheduled) en la aplicación.
 *   Se puede poner en cualquier clase de configuración; la ponemos aquí para que
 *   todo lo relacionado con la tarea esté junto.
 *
 * @ConditionalOnProperty → esta clase SOLO se crea si la propiedad
 *   "tareas.generar-franjas.activa" vale true (o si no existe: matchIfMissing = true).
 *   En los tests la ponemos a false, para que la tarea no genere franjas en ellos.
 *   Como @EnableScheduling está en esta clase, al desactivarla también se apaga.
 */
@Component
@EnableScheduling
@ConditionalOnProperty(name = "tareas.generar-franjas.activa", havingValue = "true", matchIfMissing = true)
public class TareaGenerarFranjas {

    private static final Logger log = LoggerFactory.getLogger(TareaGenerarFranjas.class);

    // Zona horaria del centro. Se usa para saber qué día es "hoy" en España, aunque
    // el servidor esté en otra zona horaria (los contenedores Docker suelen usar UTC:
    // a las 00:30 en España, en UTC todavía es el día anterior).
    private static final String ZONA_HORARIA = "Europe/Madrid";

    private final GeneradorFranjasService generadorFranjasService;

    public TareaGenerarFranjas(GeneradorFranjasService generadorFranjasService) {
        this.generadorFranjasService = generadorFranjasService;
    }

    // ===================== 1. CADA NOCHE =====================

    /**
     * Crea las franjas del día siguiente.
     *
     * @Scheduled(cron = ...) → Spring llama a este método automáticamente según la
     * expresión cron (6 campos: segundo, minuto, hora, día del mes, mes, día de la semana):
     *   "0 5 0 * * *" → segundo 0, minuto 5, hora 0, todos los días → cada día a las 00:05
     *   zone → la hora se interpreta en la zona horaria de España
     */
    @Scheduled(cron = "0 5 0 * * *", zone = ZONA_HORARIA)
    public void generarFranjasDelDiaSiguiente() {
        generar(hoy().plusDays(1));
    }

    // ===================== 2. AL ARRANCAR =====================

    /**
     * Crea las franjas de hoy y de mañana al arrancar la aplicación.
     *
     * @EventListener(ApplicationReadyEvent.class) → Spring llama a este método cuando
     * la aplicación ha terminado de arrancar del todo (base de datos, Flyway, Tomcat...).
     */
    @EventListener(ApplicationReadyEvent.class)
    public void generarFranjasAlArrancar() {
        LocalDate hoy = hoy();
        generar(hoy);
        generar(hoy.plusDays(1));
    }

    // ===================== MÉTODOS DE AYUDA =====================

    /**
     * Llama al generador para una fecha, capturando cualquier error.
     *
     * El try/catch es importante: si falla la generación de un día, lo dejamos escrito
     * en el log (log.error) y la aplicación sigue funcionando. Sin él, un fallo al
     * arrancar podría impedir que la aplicación se encendiera.
     */
    private void generar(LocalDate fecha) {
        try {
            generadorFranjasService.generarFranjas(fecha);
        } catch (Exception e) {
            // Pasar "e" como último parámetro escribe también la traza completa del error
            log.error("Error al generar las franjas del {}", fecha, e);
        }
    }

    /**
     * Fecha de hoy en la zona horaria del centro.
     */
    private LocalDate hoy() {
        return LocalDate.now(ZoneId.of(ZONA_HORARIA));
    }
}