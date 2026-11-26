package com.campusResolve;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class CampusResolveApplication {

	public static void main(String[] args) {
		SpringApplication.run(CampusResolveApplication.class, args);
	}

}
