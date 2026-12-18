package com.frontline.tickets;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@OpenAPIDefinition(info = @Info(
        title = "Frontline Tickets API",
        version = "1.0.0",
        description = "Lists events and their ticket types, and lets buyers claim tickets safely "
                + "over an unreliable connection. Validation failures, unknown resources and "
                + "conflicts return the ApiError body, where the fields map names each invalid "
                + "field or header. A body that is not valid JSON, or a path id that is not a "
                + "number, is rejected with 400 in Spring Boot's default error body, which has "
                + "timestamp, status, error and path."))
public class TicketsApiApplication {
    public static void main(String[] args) {
        SpringApplication.run(TicketsApiApplication.class, args);
    }
}
