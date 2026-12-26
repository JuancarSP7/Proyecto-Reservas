package com.portfolio.reservas.entity;

import jakarta.persistence.CascadeType;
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
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Entidad que representa una FRANJA (tabla "franjas"): un hueco de una hora, en un día
 * concreto, que SÍ se puede reservar. Por ejemplo:
 *   · "Boxeo, el lunes 4 de enero de 19:00 a 20:00" (una clase)
 *   · "Natación libre en la calle 3, el lunes 4 de enero de 10:00 a 11:00" (uso libre)
 *
 * Las franjas las crea cada noche la tarea programada para el día siguiente:
 *   · las de las clases, a partir del horario semanal (HorarioClase)
 *   · las de uso libre y alquiler, a partir del horario de apertura
 *
 * Al crear la franja se COPIAN el aforo, el precio y el monitor. Así, si mañana el
 * centro cambia el precio de la piscina, las franjas ya creadas mantienen el suyo.
 */
@Entity
@Table(name = "franjas")
@Getter
@Setter
@NoArgsConstructor
public class Franja {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // ===================== RELACIONES =====================

    // De qué actividad es la franja (boxeo, natación libre, pádel...). Obligatoria.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "actividad_id", nullable = false)
    private Actividad actividad;

    // De qué horario semanal sale. Solo en las CLASES; en el uso libre y el alquiler
    // es null (por eso optional = true, que es el valor por defecto).
    // Si se borra el horario, la columna se pone a NULL (ON DELETE SET NULL de la V3)
    // y la franja se conserva.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "horario_clase_id")
    private HorarioClase horarioClase;

    // ===================== CUÁNDO =====================

    // Inicio y fin de la franja. Siempre en punto y con una hora exacta de
    // diferencia (lo comprueban los CHECK de la V3, regla RN-14).
    @Column(nullable = false)
    private LocalDateTime inicio;

    @Column(nullable = false)
    private LocalDateTime fin;

    // ===================== AFORO Y PRECIO (copiados de la actividad) =====================

    // Cuántas personas caben (12 en boxeo, 3 en una calle de piscina, 1 en una pista de pádel).
    @Column(name = "aforo_maximo", nullable = false)
    private Integer aforoMaximo;

    // Cuántas plazas están ya reservadas. Es un CONTADOR: se suma 1 al reservar y se
    // resta 1 al cancelar, en lugar de contar las reservas cada vez (más rápido).
    // Nunca puede superar el aforo (lo comprueba el CHECK de la V3).
    // Empieza en 0, igual que el DEFAULT 0 de la columna.
    @Column(name = "plazas_ocupadas", nullable = false)
    private Integer plazasOcupadas = 0;

    // Precio de la franja (5,00 en piscina, 20,00 en pádel...). null en las clases,
    // que van incluidas en la cuota. Mismo tipo que en Actividad: NUMERIC(8,2).
    @Column(precision = 8, scale = 2)
    private BigDecimal precio;

    // Id del monitor en el servicio-usuarios. Solo en las clases; null en el resto.
    // Es un Long y no una relación por el mismo motivo que en HorarioClase: los
    // usuarios están en otra base de datos.
    @Column(name = "monitor_id")
    private Long monitorId;

    // ===================== ESTADO =====================

    // ABIERTA o CANCELADA, guardado como texto. Toda franja nueva empieza ABIERTA.
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoFranja estado = EstadoFranja.ABIERTA;

    // ===================== BLOQUEO OPTIMISTA =====================

    // @Version → Hibernate usa este número para detectar si dos personas modifican la
    // MISMA franja a la vez (por ejemplo, al reservar la última plaza):
    //   · al guardar, hace UPDATE ... WHERE id = ? AND version = <la que leyó>
    //   · y suma 1 a la versión
    // Si otra persona guardó antes, la versión ya ha cambiado, el UPDATE no modifica
    // ninguna fila y Hibernate lanza una excepción en lugar de sobrescribir sus datos.
    // NUNCA lo modificamos nosotros: lo gestiona Hibernate (empieza en 0 al guardar).
    @Version
    @Column(nullable = false)
    private Long version;

    // ===================== ESPACIOS QUE OCUPA =====================

    // @OneToMany → UNA franja ocupa MUCHOS espacios (normalmente uno; el aquagym, dos).
    //   mappedBy = "franja" → la relación la "manda" el campo franja de FranjaEspacio
    //                         (es esa tabla la que tiene la columna franja_id).
    //   cascade = ALL       → al guardar o borrar la franja, se guardan o borran
    //                         también sus FranjaEspacio. Así basta con guardar la franja.
    //   orphanRemoval = true → si quitamos un FranjaEspacio de esta lista, se borra
    //                          de la base de datos.
    // List (y no Set) porque FranjaEspacio no tiene equals(): un Set no sabría
    // comparar dos objetos nuevos que todavía no tienen id.
    @OneToMany(mappedBy = "franja", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<FranjaEspacio> espacios = new ArrayList<>();

    // ===================== MÉTODOS DE AYUDA =====================

    /**
     * Añade un espacio a la franja. Crea el FranjaEspacio (que copia el inicio de la
     * franja) y lo enlaza en los DOS sentidos. Hay que llamarlo DESPUÉS de poner el
     * inicio de la franja, porque si no la copia de "inicio" quedaría a null.
     */
    public void anadirEspacio(Espacio espacio) {
        espacios.add(new FranjaEspacio(this, espacio));
    }

    /**
     * Plazas que quedan libres. Por ejemplo, con aforo 12 y 9 ocupadas, devuelve 3.
     */
    public int getPlazasLibres() {
        return aforoMaximo - plazasOcupadas;
    }

    /**
     * Indica si ya no queda ninguna plaza libre (regla RN-01).
     */
    public boolean estaLlena() {
        return plazasOcupadas >= aforoMaximo;
    }

    /**
     * Indica si la franja está abierta (no cancelada por el centro).
     */
    public boolean estaAbierta() {
        return estado == EstadoFranja.ABIERTA;
    }
}