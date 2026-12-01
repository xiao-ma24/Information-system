package com.campus.clinic;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableScheduling
@SpringBootApplication
public class CampusClinicApplication {

	public static void main(String[] args) {
		SpringApplication.run(CampusClinicApplication.class, args);
	}

}
