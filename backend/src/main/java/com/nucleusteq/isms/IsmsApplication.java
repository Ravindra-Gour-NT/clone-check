package com.nucleusteq.isms;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * ISMS Spring Boot Application entry point.
 *
 * @EnableAsync enables background thread execution for @Async methods
 * (e.g. email dispatch in EmailService) so the API response is never
 * delayed by outbound SMTP calls.
 */
@SpringBootApplication
@EnableAsync
public class IsmsApplication {

	public static void main(String[] args) {
		SpringApplication.run(IsmsApplication.class, args);
	}

}
