package cn.ustb.lib;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class LibBackendApplication {

	public static void main(String[] args) {
		SpringApplication.run(LibBackendApplication.class, args);
	}

}
