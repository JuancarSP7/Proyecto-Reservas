package com.portfolio.reservas.service;

import java.time.LocalDate;

/**
 * Servicio que crea las FRANJAS (los huecos de una hora que se pueden reservar)
 * de un día concreto. Lo usará la tarea programada que se ejecuta cada noche para
 * crear las franjas del día siguiente.
 */
public interface GeneradorFranjasService {

    /**
     * Genera todas las franjas de la fecha indicada:
     *   · las de las clases, a partir del horario semanal (horarios_clases)
     *   · las de uso libre y alquiler, a partir del horario de apertura, sin
     *     incluir las horas en las que el espacio está ocupado por una clase
     *
     * No crea nada si ese día el centro está cerrado o si ya tiene franjas.
     *
     * Recibe la fecha (en lugar de calcular "mañana" por dentro) para poder
     * probarlo en los tests con cualquier día.
     *
     * @param fecha día para el que se generan las franjas
     * @return número de franjas creadas (0 si no se ha creado ninguna)
     */
    int generarFranjas(LocalDate fecha);
}