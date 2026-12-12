package com.meratim.capypedidos.catalogo;

import org.springframework.boot.SpringApplication;

public class TestCatalogoServiceApplication {

	public static void main(String[] args) {
		SpringApplication.from(CatalogoServiceApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
