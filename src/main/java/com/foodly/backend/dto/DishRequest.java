package com.foodly.backend.dto;

import java.math.BigDecimal;

public record DishRequest(String name, String description, BigDecimal price) {
}
