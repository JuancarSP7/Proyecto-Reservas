package com.portfolio.reservas.service.impl;

import com.portfolio.reservas.entity.Actividad;
import com.portfolio.reservas.entity.Espacio;
import com.portfolio.reservas.entity.Franja;
import com.portfolio.reservas.entity.HorarioApertura;
import com.portfolio.reservas.entity.HorarioClase;
import com.portfolio.reservas.repository.ActividadRepository;
import com.portfolio.reservas.repository.DiaCierreRepository;
import com.portfolio.reservas.repository.FranjaRepository;
import com.portfolio.reservas.repository.HorarioAperturaRepository;
import com.portfolio.reservas.repository.HorarioClaseRepository;
import com.portfolio.reservas.service.GeneradorFranjasService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Implementación del generador de franjas.
 *
 * Reglas que aplica (ver el documento de diseño):
 *   · RN-13: un espacio no puede tener dos usos a la misma hora (por eso no se crean
 *            franjas de natación libre en las calles que ocupa el aquagym)
 *   · RN-14: todas las franjas empiezan en punto, duran una hora y están dentro
 *            del horario de apertura
 *   · RN-15: un día de cierre no se generan franjas
 */
@Service
public class GeneradorFranjasServiceImpl implements GeneradorFranjasService {

    // Logger → escribe mensajes en la consola (y más adelante en los ficheros de log).
    // Lo usamos para dejar constancia de lo que hace la tarea cada noche, porque se
    // ejecuta sola y nadie la ve: si algo va mal, el log es la única pista.
    private static final Logger log = LoggerFactory.getLogger(GeneradorFranjasServiceImpl.class);

    // ===================== DEPENDENCIAS =====================

    private final DiaCierreRepository diaCierreRepository;
    private final FranjaRepository franjaRepository;
    private final HorarioClaseRepository horarioClaseRepository;
    private final HorarioAperturaRepository horarioAperturaRepository;
    private final ActividadRepository actividadRepository;

    // Inyección por constructor: Spring pasa aquí los repositorios al crear el servicio.
    // Los campos son final, así que nunca pueden quedar a null ni cambiarse después.
    public GeneradorFranjasServiceImpl(DiaCierreRepository diaCierreRepository,
                                       FranjaRepository franjaRepository,
                                       HorarioClaseRepository horarioClaseRepository,
                                       HorarioAperturaRepository horarioAperturaRepository,
                                       ActividadRepository actividadRepository) {
        this.diaCierreRepository = diaCierreRepository;
        this.franjaRepository = franjaRepository;
        this.horarioClaseRepository = horarioClaseRepository;
        this.horarioAperturaRepository = horarioAperturaRepository;
        this.actividadRepository = actividadRepository;
    }

    // ===================== MÉTODO PRINCIPAL =====================

    /**
     * @Transactional → todo el método va en UNA transacción: o se guardan todas las
     * franjas del día, o ninguna. Si algo falla a mitad, se deshace todo y el día no
     * se queda a medias. Además, mantiene abierta la sesión de Hibernate, así que
     * podemos usar las relaciones LAZY (por ejemplo, espacio.getInstalacion()).
     */
    @Override
    @Transactional
    public int generarFranjas(LocalDate fecha) {

        // 1. Día de cierre → no se crea nada (RN-15)
        if (diaCierreRepository.existsByFecha(fecha)) {
            log.info("No se generan franjas para el {}: el centro está cerrado", fecha);
            return 0;
        }

        // 2. Si ese día ya tiene franjas, no se crea nada. Así, si la tarea se ejecuta
        // dos veces (por ejemplo, al reiniciar la aplicación), no se duplican.
        // atStartOfDay() → 00:00 de ese día;  atTime(23, 59) → 23:59 de ese día.
        if (franjaRepository.existsByInicioBetween(fecha.atStartOfDay(), fecha.atTime(23, 59))) {
            log.info("No se generan franjas para el {}: ya estaban generadas", fecha);
            return 0;
        }

        DayOfWeek diaSemana = fecha.getDayOfWeek();
        List<Franja> franjas = new ArrayList<>();

        // Espacios ocupados por clases: id del espacio → horas en las que está ocupado.
        // Lo rellenan las clases (paso 3) y lo consulta el uso libre (paso 4).
        Map<Long, Set<LocalTime>> horasOcupadas = new HashMap<>();

        // 3. Clases del horario semanal
        franjas.addAll(crearFranjasDeClases(fecha, diaSemana, horasOcupadas));

        // 4. Uso libre y alquiler, en las horas que dejan libres las clases
        franjas.addAll(crearFranjasDeEspacios(fecha, diaSemana, horasOcupadas));

        // 5. Guardar todas de golpe. Gracias al cascade = ALL de Franja.espacios,
        // también se guardan sus FranjaEspacio.
        franjaRepository.saveAll(franjas);

        log.info("Generadas {} franjas para el {} ({})", franjas.size(), fecha, diaSemana);
        return franjas.size();
    }

    // ===================== PASO 3: CLASES =====================

    /**
     * Crea una franja por cada clase activa de ese día de la semana y apunta en
     * horasOcupadas los espacios que ocupa cada una.
     */
    private List<Franja> crearFranjasDeClases(LocalDate fecha, DayOfWeek diaSemana,
                                              Map<Long, Set<LocalTime>> horasOcupadas) {
        List<Franja> franjas = new ArrayList<>();

        for (HorarioClase horario : horarioClaseRepository.findByDiaSemanaAndActivoTrue(diaSemana)) {

            // Si alguna de sus salas está fuera de servicio (inactiva), la clase no
            // se puede dar ese día: no se crea su franja y se avisa en el log.
            if (!todosLosEspaciosActivos(horario.getEspacios())) {
                log.warn("No se genera la clase de {} del {} a las {}: tiene algún espacio inactivo",
                        horario.getActividad().getNombre(), fecha, horario.getHoraInicio());
                continue;
            }

            Actividad actividad = horario.getActividad();

            Franja franja = new Franja();
            franja.setActividad(actividad);
            franja.setHorarioClase(horario);
            // atTime() → une la fecha y la hora: 2027-01-04 + 19:00 = 2027-01-04T19:00
            franja.setInicio(fecha.atTime(horario.getHoraInicio()));
            franja.setFin(fecha.atTime(horario.getHoraFin()));
            // Se COPIAN de la actividad y del horario (si cambian después, esta franja no cambia)
            franja.setAforoMaximo(actividad.getAforoMaximo());
            franja.setPrecio(actividad.getPrecio());   // null: las clases van incluidas en la cuota
            franja.setMonitorId(horario.getMonitorId());

            // Los espacios se añaden DESPUÉS de poner el inicio, porque
            // FranjaEspacio copia el inicio de la franja.
            for (Espacio espacio : horario.getEspacios()) {
                franja.anadirEspacio(espacio);

                // Apuntamos que este espacio está ocupado a esta hora.
                // computeIfAbsent → si el espacio aún no está en el mapa, crea su
                // conjunto de horas vacío; después le añade la hora de la clase.
                horasOcupadas.computeIfAbsent(espacio.getId(), id -> new HashSet<>())
                        .add(horario.getHoraInicio());
            }

            franjas.add(franja);
        }
        return franjas;
    }

    // ===================== PASO 4: USO LIBRE Y ALQUILER =====================

    /**
     * Crea, para cada espacio de las actividades de uso libre y alquiler, una franja
     * por cada hora del horario de apertura, saltándose las horas ocupadas por clases.
     */
    private List<Franja> crearFranjasDeEspacios(LocalDate fecha, DayOfWeek diaSemana,
                                                Map<Long, Set<LocalTime>> horasOcupadas) {
        List<Franja> franjas = new ArrayList<>();

        // Horario de apertura de ese día, por instalación: id de la instalación → horario.
        // Ahora solo hay una (el Polideportivo), pero así funciona aunque haya más.
        Map<Long, HorarioApertura> aperturaPorInstalacion = new HashMap<>();
        for (HorarioApertura horario : horarioAperturaRepository.findByDiaSemana(diaSemana)) {
            aperturaPorInstalacion.put(horario.getInstalacion().getId(), horario);
        }

        // Reutilizamos el método que ya teníamos: carga las actividades con sus
        // espacios en una sola consulta (gracias a su @EntityGraph).
        for (Actividad actividad : actividadRepository.findAllByOrderByTipoAscNombreAsc()) {

            // Las clases ya se han creado en el paso 3
            if (actividad.esClase()) {
                continue;
            }

            for (Espacio espacio : actividad.getEspacios()) {

                // Un espacio fuera de servicio no se puede reservar
                if (!espacio.isActivo()) {
                    continue;
                }

                // Si la instalación del espacio no abre ese día, no hay franjas
                HorarioApertura apertura = aperturaPorInstalacion.get(espacio.getInstalacion().getId());
                if (apertura == null) {
                    continue;
                }

                // Horas ocupadas por clases en este espacio (conjunto vacío si ninguna).
                // getOrDefault → devuelve el valor del mapa o, si no está, el valor por defecto.
                Set<LocalTime> ocupadas = horasOcupadas.getOrDefault(espacio.getId(), Set.of());

                // Una franja por cada hora en punto entre la apertura y el cierre.
                // Si abre a las 08:00 y cierra a las 22:00: 08:00, 09:00 ... 21:00
                // (la última empieza a las 21:00 y termina a las 22:00, a la hora del cierre).
                for (LocalTime hora = apertura.getHoraApertura();
                     hora.isBefore(apertura.getHoraCierre());
                     hora = hora.plusHours(1)) {

                    // Si a esta hora hay una clase en este espacio, se salta (RN-13)
                    if (ocupadas.contains(hora)) {
                        continue;
                    }

                    Franja franja = new Franja();
                    franja.setActividad(actividad);
                    franja.setInicio(fecha.atTime(hora));
                    franja.setFin(fecha.atTime(hora.plusHours(1)));
                    franja.setAforoMaximo(actividad.getAforoMaximo());
                    franja.setPrecio(actividad.getPrecio());   // 5,00 en piscina, 20,00 en pádel...
                    // horarioClase y monitorId se quedan a null: no es una clase
                    franja.anadirEspacio(espacio);

                    franjas.add(franja);
                }
            }
        }
        return franjas;
    }

    // ===================== MÉTODOS DE AYUDA =====================

    /**
     * Indica si todos los espacios de la lista están activos.
     * allMatch → devuelve true solo si TODOS cumplen la condición.
     */
    private boolean todosLosEspaciosActivos(Set<Espacio> espacios) {
        return espacios.stream().allMatch(Espacio::isActivo);
    }
}