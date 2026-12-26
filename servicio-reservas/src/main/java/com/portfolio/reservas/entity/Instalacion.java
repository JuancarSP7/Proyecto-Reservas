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

/**
 * Entidad que representa un centro deportivo (tabla "instalaciones").
 *
 * De momento solo hay una (el Polideportivo Municipal, insertado en la migración V2),
 * pero el modelo permite tener varias.
 *
 * NOTA: esta entidad NO tiene listas de sus espacios ni de sus horarios.
 * Las relaciones se definen solo en el otro lado (Espacio → Instalacion,
 * HorarioApertura → Instalacion). Son relaciones "unidireccionales":
 *   · son más sencillas de entender y de mantener
 *   · evitan cargar sin querer cientos de espacios al leer una instalación
 * Cuando necesitemos los espacios de una instalación, los buscaremos con
 * una consulta en el repositorio.
 */
// @Entity → esta clase es una entidad que se guarda en la base de datos.
@Entity

// @Table → nombre exacto de la tabla en la base de datos.
@Table(name = "instalaciones")

// @Getter / @Setter (Lombok) → generan getters y setters de todos los campos.
@Getter
@Setter

// @NoArgsConstructor (Lombok) → constructor vacío, obligatorio para JPA.
@NoArgsConstructor

// No usamos @Data de Lombok en entidades: genera equals(), hashCode() y toString()
// con TODOS los campos, y con relaciones puede provocar bucles infinitos.
public class Instalacion {

    // @Id → clave primaria. @GeneratedValue(IDENTITY) → la genera la base de datos (BIGSERIAL).
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Columna obligatoria, máximo 100 caracteres y única (uk_instalaciones_nombre)
    @Column(nullable = false, unique = true, length = 100)
    private String nombre;

    // Columna opcional (puede ser null), máximo 200 caracteres
    @Column(length = 200)
    private String direccion;
}