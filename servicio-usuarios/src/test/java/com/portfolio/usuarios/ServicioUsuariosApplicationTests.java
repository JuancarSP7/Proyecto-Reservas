package com.portfolio.usuarios;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/**
 * TEST DE INTEGRACIÓN: comprueba que la aplicación COMPLETA arranca.
 *
 * Es el test más sencillo y a la vez uno de los más útiles: si falta un bean,
 * una propiedad, una entidad no coincide con su tabla o una migración de Flyway
 * tiene un error, la aplicación no arrancaría y este test fallaría.
 */

// @SpringBootTest → arranca la aplicación ENTERA (todos los beans, como en producción),
// a diferencia de @WebMvcTest, que solo arranca la capa web.
@SpringBootTest

// @Import → añade el contenedor de PostgreSQL de Testcontainers.
// La aplicación se conectará a él en lugar de a la base de datos de desarrollo.
@Import(TestcontainersConfiguration.class)

// @ActiveProfiles("test") → activa el perfil "test" (src/test/resources/application-test.properties)
// en lugar del perfil "dev" que pone application.properties. Así el test no necesita
// el .env ni el contenedor del docker-compose.
@ActiveProfiles("test")
class ServicioUsuariosApplicationTests {

	/**
	 * No tiene código dentro a propósito: si Spring consigue arrancar la aplicación
	 * completa (conectarse a PostgreSQL, ejecutar Flyway, validar las entidades
	 * y crear todos los beans), el test pasa. Si algo falla al arrancar, el test falla.
	 */
	@Test
	@DisplayName("La aplicación arranca correctamente con una base de datos PostgreSQL real")
	void contextLoads() {
	}
}