package com.portfolio.reservas.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

/**
 * Entidad que representa un día en el que el centro está CERRADO (tabla "dias_cierre"):
 * un festivo nacional, un día de mantenimiento...
 *
 * Los gestiona el administrador. Un día de cierre no se generan franjas, así que no
 * se puede reservar nada (regla RN-15). Si se cierra un día que ya tenía reservas,
 * se cancelan y se avisa a los afectados (RN-16).
 *
 * Es una tabla independiente: no tiene relaciones con otras tablas.
 */
@Entity
@Table(name = "dias_cierre")
@Getter
@Setter
@NoArgsConstructor
public class DiaCierre {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // ===================== DATOS DEL CIERRE =====================

    // LocalDate → solo la fecha, sin hora (como el tipo DATE de PostgreSQL).
    // Ejemplo: 2027-01-06 (Reyes).
    //   unique = true → no puede haber dos cierres el mismo día
    //                   (lo garantiza la restricción UNIQUE de la V3).
    @Column(nullable = false, unique = true)
    private LocalDate fecha;

    // Texto libre que escribe el administrador, por ejemplo
    // "Festivo nacional: Navidad" o "Mantenimiento de la piscina".
    // Coincide con la columna VARCHAR(200) NOT NULL de la V3.
    @Column(nullable = false, length = 200)
    private String motivo;
}