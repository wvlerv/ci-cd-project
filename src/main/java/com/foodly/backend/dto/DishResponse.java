package com.foodly.backend.dto;

import com.foodly.backend.entity.Dish;

import java.math.BigDecimal;
import java.util.UUID;

public record DishResponse(UUID id, String name, String description, BigDecimal price) {

	public static DishResponse from(Dish dish) {
		return new DishResponse(dish.getId(), dish.getName(), dish.getDescription(), dish.getPrice());
	}
}
