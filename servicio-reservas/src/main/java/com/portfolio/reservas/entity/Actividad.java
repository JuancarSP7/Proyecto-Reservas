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
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Set;

/**
 * Entidad que representa algo que se puede hacer en el centro (tabla "actividades"):
 * una clase (boxeo, yoga...), un uso libre (natación libre...) o un alquiler (pádel).
 *
 * Cada actividad sabe en qué espacios se puede hacer, a través de la tabla
 * intermedia "actividad_espacios" (relación N:M).
 */
@Entity
@Table(name = "actividades")
@Getter
@Setter
@NoArgsConstructor
public class Actividad {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // ===================== DATOS DE LA ACTIVIDAD =====================

    // Columna obligatoria, máximo 100 caracteres y única (uk_actividades_nombre)
    @Column(nullable = false, unique = true, length = 100)
    private String nombre;

    @Column(length = 500)
    private String descripcion;

    // Se guarda como texto ("CLASE", "USO_LIBRE", "ALQUILER"), igual que TipoEspacio
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TipoActividad tipo;

    // Aforo POR DEFECTO de las franjas de esta actividad (12 en boxeo, 3 por calle en
    // la piscina...). Al crear una franja, se copiará este valor en ella.
    // Integer (y no int) para que coincida con la columna INTEGER y admita comprobaciones.
    @Column(name = "aforo_maximo", nullable = false)
    private Integer aforoMaximo;

    // BigDecimal → el tipo de Java para cantidades EXACTAS, como el dinero.
    // Nunca se usan double o float para dinero, porque redondean
    // (en double, 0.1 + 0.2 da 0.30000000000000004).
    //   precision = 8 → hasta 8 dígitos en total
    //   scale = 2     → de ellos, 2 decimales (hasta 999.999,99)
    // Coincide con la columna NUMERIC(8,2) de la V1.
    // Es null en las CLASES (van incluidas en la cuota).
    @Column(precision = 8, scale = 2)
    private BigDecimal precio;

    // ===================== RELACIÓN N:M CON LOS ESPACIOS =====================

    // @ManyToMany → relación "muchos a muchos": una actividad se puede hacer en varios
    // espacios (la natación libre, en las 8 calles), y en un espacio se pueden hacer
    // varias actividades (en la Sala de actividades dirigidas: body pump, zumba, GAP...).
    //   fetch = LAZY → los espacios NO se cargan al leer la actividad, solo cuando se usan.
    //                  (En servicio-usuarios los roles eran EAGER porque se necesitaban
    //                  siempre para el login; aquí no hace falta cargarlos siempre.)
    @ManyToMany(fetch = FetchType.LAZY)

    // @JoinTable → describe la TABLA INTERMEDIA que une actividades y espacios:
    //   name               → nombre de la tabla intermedia: "actividad_espacios"
    //   joinColumns        → columna que apunta a ESTA entidad (Actividad): "actividad_id"
    //   inverseJoinColumns → columna que apunta a la OTRA entidad (Espacio): "espacio_id"
    // En Java solo vemos un Set<Espacio>; JPA se encarga de leer y escribir en la tabla intermedia.
    @JoinTable(
            name = "actividad_espacios",
            joinColumns = @JoinColumn(name = "actividad_id"),
            inverseJoinColumns = @JoinColumn(name = "espacio_id")
    )
    // Set (y no List) porque una actividad no puede tener el mismo espacio repetido
    // (la clave primaria compuesta de actividad_espacios tampoco lo permite).
    // Se inicializa vacío para evitar NullPointerException al añadir espacios.
    private Set<Espacio> espacios = new HashSet<>();

    // ===================== MÉTODOS DE AYUDA =====================

    /**
     * Indica si la actividad es una clase (incluida en la cuota, solo para socios).
     * Así, en el código escribiremos actividad.esClase() en lugar de
     * actividad.getTipo() == TipoActividad.CLASE, que se lee peor.
     */
    public boolean esClase() {
        return tipo == TipoActividad.CLASE;
    }
}