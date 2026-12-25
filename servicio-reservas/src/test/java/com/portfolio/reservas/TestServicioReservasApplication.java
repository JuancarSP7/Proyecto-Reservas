package com.portfolio.reservas;

import org.springframework.boot.SpringApplication;

public class TestServicioReservasApplication {

	public static void main(String[] args) {
		SpringApplication.from(ServicioReservasApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
