package com.portfolio.reservas.entity;

/**
 * Estados posibles de una franja. Se guardan como texto en la columna "estado"
 * de la tabla "franjas" (el CHECK de la V3 solo admite estos dos valores).
 */
public enum EstadoFranja {

    // La franja se puede reservar (si quedan plazas y no ha empezado).
    ABIERTA,

    // El centro ha cancelado la franja: por ejemplo, porque el monitor está enfermo
    // (RN-12) o porque se ha cerrado ese día (RN-16). Sus reservas se cancelan.
    CANCELADA
}