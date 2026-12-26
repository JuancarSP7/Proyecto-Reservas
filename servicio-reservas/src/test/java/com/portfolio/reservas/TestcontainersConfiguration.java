package com.portfolio.reservas;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Configuración de Testcontainers para los tests de INTEGRACIÓN.
 *
 * Define un contenedor de PostgreSQL de usar y tirar. Cualquier test que
 * importe esta clase (@Import(TestcontainersConfiguration.class)) hará que:
 *   1. Testcontainers arranque un PostgreSQL nuevo en Docker.
 *   2. Spring se conecte a él automáticamente (gracias a @ServiceConnection).
 *   3. Flyway ejecute las migraciones (V1, V2...) y cree las tablas y el catálogo.
 *   4. Al terminar los tests, el contenedor se pare y se borre.
 *
 * Así los tests usan una base de datos REAL (la misma versión que en desarrollo)
 * pero aislada: nunca tocan los datos de desarrollo de reservas_db.
 *
 * La generó start.spring.io al elegir la dependencia Testcontainers; la hemos
 * dejado igual que la de servicio-usuarios.
 *
 * REQUISITO: Docker Desktop tiene que estar abierto al ejecutar los tests.
 */
// @TestConfiguration → como @Configuration, pero SOLO para tests:
// Spring no la carga al arrancar la aplicación normal.
// proxyBeanMethods = false → optimización recomendada cuando los métodos @Bean
// no se llaman entre sí.
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

	/**
	 * El contenedor de PostgreSQL, como un bean de Spring.
	 *
	 * Al ser un bean, Spring se encarga de su ciclo de vida: lo arranca antes
	 * de crear la conexión a la base de datos y lo para al terminar.
	 *
	 * @ServiceConnection → Spring lee del contenedor su URL, usuario y contraseña
	 * (Testcontainers usa un puerto ALEATORIO libre cada vez) y configura con ellos
	 * la conexión a la base de datos.
	 *
	 * "postgres:17" → la MISMA imagen que usamos en el docker-compose.yml, para que
	 * los tests se parezcan lo más posible al entorno real.
	 */
	@Bean
	@ServiceConnection
	PostgreSQLContainer contenedorPostgres() {
		return new PostgreSQLContainer("postgres:17");
	}
}