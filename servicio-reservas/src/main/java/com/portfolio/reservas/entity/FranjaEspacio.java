package com.portfolio.reservas.entity;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Entidad que representa QUÉ ESPACIO OCUPA CADA FRANJA (tabla "franja_espacios").
 * Por ejemplo: "la franja de aquagym del lunes a las 11:00 ocupa la calle 7".
 *
 * Es una tabla intermedia N:M entre franjas y espacios, pero NO es "pura": tiene una
 * columna extra, "inicio" (copia del inicio de la franja). Gracias a ella, la base de
 * datos garantiza con UNIQUE (espacio_id, inicio) que un espacio no esté en dos franjas
 * a la misma hora (regla RN-13). Por esa columna extra no sirve un @ManyToMany y la
 * tabla necesita su propia entidad.
 */
@Entity
@Table(name = "franja_espacios")
@Getter
@Setter
@NoArgsConstructor
public class FranjaEspacio {

    // ===================== CLAVE PRIMARIA COMPUESTA =====================

    // @EmbeddedId → la clave primaria es un objeto FranjaEspacioId con dos campos
    // (franjaId, espacioId), en lugar de un solo Long con @Id.
    // Se inicializa vacío para que Hibernate pueda rellenarlo (ver @MapsId).
    @EmbeddedId
    private FranjaEspacioId id = new FranjaEspacioId();

    // ===================== RELACIONES =====================

    // @ManyToOne → MUCHAS filas de franja_espacios son de UNA franja
    // (la franja de aquagym tiene dos: calle 7 y calle 8).
    //
    // @MapsId("franjaId") → "la columna franja_id de esta relación ES la parte
    // franjaId de la clave". Así la columna no se mapea dos veces, y Hibernate
    // copia en la clave el id de la franja automáticamente al guardar (aunque
    // la franja sea nueva y todavía no tenga id).
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId("franjaId")
    @JoinColumn(name = "franja_id")
    private Franja franja;

    // Lo mismo para el espacio: la columna espacio_id es la parte espacioId de la clave.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId("espacioId")
    @JoinColumn(name = "espacio_id")
    private Espacio espacio;

    // ===================== COLUMNA EXTRA =====================

    // Copia del inicio de la franja. Siempre debe ser IGUAL que franja.getInicio():
    // lo garantiza la clave foránea doble (franja_id, inicio) → franjas(id, inicio)
    // de la V3, y en Java lo asegura el constructor de abajo, que la copia.
    // LocalDateTime → fecha y hora sin zona horaria (como TIMESTAMP de PostgreSQL).
    @Column(nullable = false)
    private LocalDateTime inicio;

    // ===================== CONSTRUCTOR =====================

    /**
     * Crea la relación entre una franja y un espacio, copiando el inicio de la franja.
     * Lo usa Franja.anadirEspacio(): no hace falta llamarlo directamente.
     */
    public FranjaEspacio(Franja franja, Espacio espacio) {
        this.franja = franja;
        this.espacio = espacio;
        this.inicio = franja.getInicio();
        // El id del espacio ya se conoce; el de la franja lo rellenará Hibernate
        // al guardar (gracias a @MapsId), porque una franja nueva aún no tiene id.
        this.id = new FranjaEspacioId(franja.getId(), espacio.getId());
    }
}