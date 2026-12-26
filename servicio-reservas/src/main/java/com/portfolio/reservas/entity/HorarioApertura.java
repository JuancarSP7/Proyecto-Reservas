package com.portfolio.reservas.entity;

import com.portfolio.reservas.entity.converter.DiaSemanaConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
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

import java.time.DayOfWeek;
import java.time.LocalTime;

/**
 * Entidad que representa el horario de una instalación en un día de la semana
 * (tabla "horarios_apertura").
 *
 * Ejemplo: Polideportivo Municipal, LUNES, de 08:00 a 22:00.
 *
 * La usará la tarea que genera las franjas cada noche: para saber qué franjas
 * crear mañana, mirará a qué hora abre y cierra el centro ese día de la semana.
 */
@Entity
@Table(name = "horarios_apertura")
@Getter
@Setter
@NoArgsConstructor
public class HorarioApertura {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // ===================== RELACIÓN CON LA INSTALACIÓN =====================

    // @ManyToOne → relación "muchos a uno": MUCHOS horarios pertenecen a UNA instalación
    // (uno por cada día de la semana).
    //   fetch = LAZY → la instalación NO se carga de la base de datos hasta que se usa
    //                  (por ejemplo, al llamar a getInstalacion().getNombre()).
    //                  Así evitamos consultas innecesarias. Es la opción recomendada
    //                  para @ManyToOne (por defecto sería EAGER).
    //   optional = false → todo horario tiene que tener instalación (columna NOT NULL).
    @ManyToOne(fetch = FetchType.LAZY, optional = false)

    // @JoinColumn → la columna de ESTA tabla que guarda la clave foránea: instalacion_id.
    @JoinColumn(name = "instalacion_id", nullable = false)
    private Instalacion instalacion;

    // ===================== DÍA Y HORAS =====================

    // En la base de datos es un número (1-7); en Java, un DayOfWeek (MONDAY...).
    // @Convert → usa nuestro DiaSemanaConverter para traducir entre los dos.
    @Convert(converter = DiaSemanaConverter.class)
    @Column(name = "dia_semana", nullable = false)
    private DayOfWeek diaSemana;

    // LocalTime → solo la hora, sin fecha (como el tipo TIME de PostgreSQL). Ejemplo: 08:00.
    @Column(name = "hora_apertura", nullable = false)
    private LocalTime horaApertura;

    @Column(name = "hora_cierre", nullable = false)
    private LocalTime horaCierre;
}