package com.portfolio.reservas.entity;

/**
 * Tipos de actividad del centro deportivo.
 *
 * El tipo decide las reglas que se aplican al reservar:
 *   · quién puede reservar (las clases, solo los socios con cuota activa)
 *   · si se paga en cada reserva (uso libre y alquiler) o no (clases)
 *   · si cuenta para la penalización por no presentarse (solo las clases)
 *
 * Los valores coinciden EXACTAMENTE con los que admite la restricción
 * ck_actividades_tipo de la migración V1.
 */
public enum TipoActividad {

    /** Clase con monitor y horario fijo. Solo para socios; incluida en la cuota mensual. */
    CLASE,

    /** Uso de un espacio compartido con otras personas (natación libre, atletismo libre). Se paga. */
    USO_LIBRE,

    /** Uso de un espacio entero (una pista de pádel). Se paga. */
    ALQUILER
}