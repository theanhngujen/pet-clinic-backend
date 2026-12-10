package vn.phsms;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * PHSMS backend: one deployable modular monolith (ADR-001). Each business module is a direct
 * sub-package of {@code vn.phsms} and owns one database schema (SDS 02 §1).
 */
@SpringBootApplication
public class PhsmsApplication {

    public static void main(String[] args) {
        SpringApplication.run(PhsmsApplication.class, args);
    }
}
