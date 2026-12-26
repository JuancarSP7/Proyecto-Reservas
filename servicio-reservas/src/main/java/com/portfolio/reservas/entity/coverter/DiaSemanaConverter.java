package com.portfolio.reservas.entity.converter;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

import java.time.DayOfWeek;

/**
 * Convierte el día de la semana entre Java y la base de datos:
 *
 *   Java (DayOfWeek)      Base de datos (SMALLINT)
 *   DayOfWeek.MONDAY  ←→  1
 *   DayOfWeek.TUESDAY ←→  2
 *   ...
 *   DayOfWeek.SUNDAY  ←→  7
 *
 * ¿Por qué? En la tabla guardamos un número (es lo más sencillo y ocupa poco),
 * pero en el código es mucho más legible y seguro escribir DayOfWeek.SATURDAY
 * que un 6. Con este conversor, JPA hace la traducción solo, en los dos sentidos.
 *
 * Coincide con la regla de la migración V1 (dia_semana entre 1 y 7), porque Java
 * numera los días igual: DayOfWeek.getValue() devuelve 1 para el lunes y 7 para el domingo.
 *
 * Usamos Short (y no Integer) porque la columna es SMALLINT. Con ddl-auto=validate,
 * Hibernate comprueba que los tipos coinciden, y un Integer esperaría una columna INTEGER.
 */
// @Converter → marca la clase como un conversor de JPA.
// Se usa en la entidad con @Convert(converter = DiaSemanaConverter.class).
@Converter
public class DiaSemanaConverter implements AttributeConverter<DayOfWeek, Short> {

    /**
     * De Java a la base de datos: al GUARDAR.
     * DayOfWeek.MONDAY → 1
     */
    @Override
    public Short convertToDatabaseColumn(DayOfWeek diaSemana) {
        // Si el valor es null, guardamos null (la columna es NOT NULL,
        // así que la propia base de datos daría el error)
        if (diaSemana == null) {
            return null;
        }
        // getValue() devuelve un int (1-7); lo convertimos a short
        return (short) diaSemana.getValue();
    }

    /**
     * De la base de datos a Java: al LEER.
     * 1 → DayOfWeek.MONDAY
     */
    @Override
    public DayOfWeek convertToEntityAttribute(Short valor) {
        if (valor == null) {
            return null;
        }
        // DayOfWeek.of(1) devuelve MONDAY, DayOfWeek.of(7) devuelve SUNDAY
        return DayOfWeek.of(valor);
    }
}