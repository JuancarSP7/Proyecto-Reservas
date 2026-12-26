package com.portfolio.reservas.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Entidad que representa un espacio de una instalación (tabla "espacios"):
 * una calle de la piscina, una calle de atletismo, una pista de pádel o una sala.
 *
 * Cada espacio se reserva por separado. Por eso cada calle de la piscina es un
 * espacio distinto ("Piscina - Calle 1", "Piscina - Calle 2"...).
 */
@Entity
@Table(name = "espacios")
@Getter
@Setter
@NoArgsConstructor
public class Espacio {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // ===================== RELACIÓN CON LA INSTALACIÓN =====================

    // MUCHOS espacios pertenecen a UNA instalación.
    // LAZY: la instalación solo se carga si se necesita.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "instalacion_id", nullable = false)
    private Instalacion instalacion;

    // ===================== DATOS DEL ESPACIO =====================

    // Por ejemplo: "Piscina - Calle 3", "Pista de pádel 2", "Sala de combate".
    // No lleva unique = true porque el nombre es único DENTRO de cada instalación
    // (restricción uk_espacios_instalacion_nombre de la V1), no en toda la tabla.
    @Column(nullable = false, length = 100)
    private String nombre;

    // @Enumerated(EnumType.STRING) → guarda el enum como TEXTO ("CALLE_PISCINA").
    // Si no lo pusiéramos, JPA guardaría su POSICIÓN en el enum (0, 1, 2...), y si algún
    // día añadiéramos un valor en medio, todos los datos guardados cambiarían de
    // significado sin avisar. Con STRING, además, la tabla se entiende al consultarla.
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private TipoEspacio tipo;

    // false = cerrado (mantenimiento, obras...): no se generarán sus franjas.
    // En la base de datos tiene DEFAULT TRUE; en Java lo inicializamos igual.
    // OJO: en los campos boolean, Lombok genera isActivo() en lugar de getActivo().
    @Column(nullable = false)
    private boolean activo = true;
}