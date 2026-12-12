package com.smartparking;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point of the Smart Parking Management System (Spring Boot Web Application).
 *
 * @SpringBootApplication enables:
 *   - Component scanning across com.smartparking.*
 *   - Auto-configuration for Spring Web, Spring Data JPA, and MySQL
 */
@SpringBootApplication
public class SmartParkingApplication {

    public static void main(String[] args) {
        SpringApplication.run(SmartParkingApplication.class, args);
    }
}
