package com.portfolio.reservas.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;

/**
 * Clave primaria COMPUESTA de la tabla "franja_espacios": (franja_id, espacio_id).
 *
 * Cuando una clave primaria tiene varias columnas, JPA necesita una clase aparte
 * que las agrupe. Esta clase no es una entidad: no tiene tabla propia, sino que se
 * "incrusta" (@Embeddable) dentro de la entidad FranjaEspacio.
 *
 * JPA exige que una clase de clave compuesta:
 *   · implemente Serializable
 *   · tenga un constructor vacío
 *   · implemente equals() y hashCode(), porque JPA compara claves para saber si
 *     dos objetos son la misma fila. Lombok los genera con @EqualsAndHashCode.
 */
@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
public class FranjaEspacioId implements Serializable {

    // Id de la franja (primera parte de la clave)
    @Column(name = "franja_id")
    private Long franjaId;

    // Id del espacio (segunda parte de la clave)
    @Column(name = "espacio_id")
    private Long espacioId;
}