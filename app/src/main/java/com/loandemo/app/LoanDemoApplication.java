package com.loandemo.app;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication(scanBasePackages = "com.loandemo")
@EnableJpaRepositories(basePackages = "com.loandemo")
@EntityScan(basePackages = "com.loandemo")
@EnableScheduling
public class LoanDemoApplication {

    public static void main(String[] args) {
        SpringApplication.run(LoanDemoApplication.class, args);
    }
}
