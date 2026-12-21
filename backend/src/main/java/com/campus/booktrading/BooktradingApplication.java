package com.campus.booktrading;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableScheduling
@SpringBootApplication
public class BooktradingApplication {

	public static void main(String[] args) {
		SpringApplication.run(BooktradingApplication.class, args);
	}

}
