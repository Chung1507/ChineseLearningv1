package com.chineselearning;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@org.springframework.scheduling.annotation.EnableScheduling
@SpringBootApplication
public class ChineseLearningApplication {

	public static void main(String[] args) {
		SpringApplication.run(ChineseLearningApplication.class, args);
	}

}
