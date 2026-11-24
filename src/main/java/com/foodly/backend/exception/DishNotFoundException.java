package com.foodly.backend.exception;

public class DishNotFoundException extends RuntimeException {

	public DishNotFoundException() {
		super("Dish not found");
	}

}