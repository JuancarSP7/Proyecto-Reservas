package com.portfolio.reservas.dto;

import com.portfolio.reservas.entity.TipoEspacio;

/**
 * Datos de un espacio que devolvemos en la API.
 * Ejemplo en JSON: { "id": 3, "nombre": "Piscina - Calle 3", "tipo": "CALLE_PISCINA" }
 *
 * Es un record: solo transporta datos y no se puede modificar una vez creado.
 * No incluye la instalación ni el campo "activo": de momento no le hacen falta
 * a quien consulta el catálogo.
 */
public record EspacioResponse(
        Long id,
        String nombre,
        TipoEspacio tipo
) {
}