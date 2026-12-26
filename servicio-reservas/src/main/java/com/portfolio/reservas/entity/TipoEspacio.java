package com.portfolio.reservas.entity;

/**
 * Tipos de espacio que hay en una instalación.
 *
 * Es un enum: un tipo con una lista CERRADA de valores posibles. Si escribimos
 * un valor que no existe, el código ni siquiera compila. Es mucho más seguro
 * que guardar el tipo como un String libre, donde un "SALA" y un "Sala" serían
 * valores distintos.
 *
 * Los valores coinciden EXACTAMENTE con los que admite la restricción
 * ck_espacios_tipo de la migración V1. En la base de datos se guardan como texto
 * (gracias a @Enumerated(EnumType.STRING) en la entidad Espacio).
 */
public enum TipoEspacio {

    /** Una calle de la piscina (aforo compartido, por ejemplo 3 personas) */
    CALLE_PISCINA,

    /** Una calle de la pista de atletismo (aforo compartido, por ejemplo 2 personas) */
    CALLE_ATLETISMO,

    /** Una pista de pádel (se alquila entera) */
    PISTA_PADEL,

    /** Una sala para clases (boxeo, yoga, ciclo indoor...) */
    SALA
}