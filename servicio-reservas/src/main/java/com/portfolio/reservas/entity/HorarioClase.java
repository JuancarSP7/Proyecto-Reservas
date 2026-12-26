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
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.HashSet;
import java.util.Set;

/**
 * Entidad que representa una clase del HORARIO SEMANAL fijo (tabla "horarios_clases").
 * Por ejemplo: "Boxeo, los lunes a las 19:00, en la Sala de combate, con el monitor 1001".
 *
 * Ojo: esto NO es una clase concreta que se pueda reservar. Es la "plantilla" que se
 * repite cada semana. A partir de ella, la tarea programada crea cada noche las
 * FRANJAS del día siguiente (Boxeo del lunes 4 de enero a las 19:00, del lunes 11...),
 * que son las que sí se reservan.
 */
@Entity
@Table(name = "horarios_clases")
@Getter
@Setter
@NoArgsConstructor
public class HorarioClase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // ===================== RELACIÓN CON LA ACTIVIDAD =====================

    // @ManyToOne → relación "muchos a uno": MUCHOS horarios son de UNA actividad
    // (el boxeo tiene 4 horarios a la semana: lunes, miércoles, viernes y sábado).
    //   fetch = LAZY     → la actividad NO se carga hasta que se usa (por defecto
    //                      sería EAGER), igual que en HorarioApertura.
    //   optional = false → todo horario tiene que tener actividad (columna NOT NULL).
    @ManyToOne(fetch = FetchType.LAZY, optional = false)

    // @JoinColumn → la columna de ESTA tabla que guarda la clave foránea: actividad_id.
    @JoinColumn(name = "actividad_id", nullable = false)
    private Actividad actividad;

    // ===================== DÍA Y HORA =====================

    // En la base de datos es un número (1-7); en Java, un DayOfWeek (MONDAY...).
    // Usamos el mismo DiaSemanaConverter que en HorarioApertura.
    @Convert(converter = DiaSemanaConverter.class)
    @Column(name = "dia_semana", nullable = false)
    private DayOfWeek diaSemana;

    // Hora a la que EMPIEZA la clase. No guardamos la hora de fin porque todas las
    // clases duran exactamente una hora (regla RN-14): la calcula getHoraFin().
    @Column(name = "hora_inicio", nullable = false)
    private LocalTime horaInicio;

    // ===================== MONITOR =====================

    // Id del monitor en el servicio-usuarios (por ejemplo, 1001 = Carlos).
    // Es un simple Long, NO una relación (@ManyToOne), porque los usuarios están en
    // OTRA base de datos (usuarios_db) y JPA no puede unir tablas de dos bases de datos.
    // Por eso la columna tampoco tiene clave foránea.
    @Column(name = "monitor_id", nullable = false)
    private Long monitorId;

    // ===================== ESTADO =====================

    // Si es false, la clase deja de impartirse y ya no se generan sus franjas, pero
    // el horario no se borra (así no se pierde el historial de las franjas antiguas).
    // boolean (primitivo) porque nunca puede ser null; con Lombok, su getter se
    // llama isActivo() en lugar de getActivo().
    // Empieza en true, igual que el DEFAULT TRUE de la columna.
    @Column(nullable = false)
    private boolean activo = true;

    // ===================== RELACIÓN N:M CON LOS ESPACIOS =====================

    // Qué espacios ocupa esta clase. Casi siempre es una sala, pero el aquagym ocupa
    // DOS calles de la piscina. Es igual que la relación de Actividad con sus espacios,
    // pero con la tabla intermedia "horario_clase_espacios":
    //   joinColumns        → columna que apunta a ESTA entidad: "horario_clase_id"
    //   inverseJoinColumns → columna que apunta a Espacio: "espacio_id"
    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "horario_clase_espacios",
            joinColumns = @JoinColumn(name = "horario_clase_id"),
            inverseJoinColumns = @JoinColumn(name = "espacio_id")
    )
    private Set<Espacio> espacios = new HashSet<>();

    // ===================== MÉTODOS DE AYUDA =====================

    /**
     * Devuelve la hora a la que TERMINA la clase: una hora después de empezar.
     * Por ejemplo, si empieza a las 19:00, devuelve 20:00.
     * La usaremos al crear las franjas y al mostrar el horario.
     */
    public LocalTime getHoraFin() {
        return horaInicio.plusHours(1);
    }
}