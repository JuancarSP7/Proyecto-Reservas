package com.portfolio.reservas;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/**
 * TEST DE INTEGRACIÓN: comprueba que la aplicación COMPLETA arranca.
 *
 * Si falta un bean, una propiedad, una entidad no coincide con su tabla o una
 * migración de Flyway tiene un error, la aplicación no arrancaría y este test fallaría.
 */

// @SpringBootTest → arranca la aplicación ENTERA, como en producción.
@SpringBootTest

// @Import → añade el contenedor de PostgreSQL de Testcontainers.
@Import(TestcontainersConfiguration.class)

// @ActiveProfiles("test") → usa application-test.properties en lugar del perfil "dev".
@ActiveProfiles("test")
class ServicioReservasApplicationTests {

	/**
	 * Sin código dentro a propósito: si Spring consigue arrancar la aplicación
	 * completa (conectarse a PostgreSQL, ejecutar las migraciones V1 y V2,
	 * validar las entidades y crear todos los beans), el test pasa.
	 */
	@Test
	@DisplayName("La aplicación arranca correctamente con una base de datos PostgreSQL real")
	void contextLoads() {
	}
}