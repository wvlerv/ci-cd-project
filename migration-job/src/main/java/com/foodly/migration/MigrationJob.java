package com.foodly.migration;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.util.UUID;

@SpringBootApplication
public class MigrationJob {

	public static void main(String[] args) {
		SpringApplication.run(MigrationJob.class, args);
	}

	@Bean
	CommandLineRunner migrate(JdbcTemplate jdbcTemplate) {
		return args -> {
			jdbcTemplate.execute("CREATE TABLE IF NOT EXISTS dishes (" +
					"id UUID PRIMARY KEY, " +
					"name VARCHAR(255) NOT NULL, " +
					"description VARCHAR(1000), " +
					"price NUMERIC(38, 2) NOT NULL)");

			seedDish(jdbcTemplate, "b099cc6c-bb17-4957-9509-f538778d836b", "Margherita Pizza",
					"Classic pizza with tomato sauce, mozzarella, and basil", new BigDecimal("12.50"));
			seedDish(jdbcTemplate, "9218d1e5-8fd2-4bba-9d07-fe7879bf276d", "Vanilla Ice Cream",
					"Creamy vanilla ice cream", new BigDecimal("5.25"));
			seedDish(jdbcTemplate, "6de0f899-dcc8-4839-b304-bfcbc6ffd3d2", "Cheeseburger",
					"Beef burger with cheese, lettuce, and tomato", new BigDecimal("12.50"));

			System.out.println("Database migration applied: dishes table and initial records are ready");
		};
	}

	private void seedDish(JdbcTemplate jdbcTemplate, String id, String name, String description,
			BigDecimal price) {
		jdbcTemplate.update("""
				INSERT INTO dishes (id, name, description, price)
				VALUES (?, ?, ?, ?)
				ON CONFLICT (id) DO UPDATE SET
					name = EXCLUDED.name,
					description = EXCLUDED.description,
					price = EXCLUDED.price
				""", UUID.fromString(id), name, description, price);
	}
}
