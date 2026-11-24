package com.foodly.backend.service;

import com.foodly.backend.dto.DishRequest;
import com.foodly.backend.dto.DishResponse;
import com.foodly.backend.entity.Dish;
import com.foodly.backend.exception.DishNotFoundException;
import com.foodly.backend.exception.InvalidDishException;
import com.foodly.backend.repository.DishRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
public class DishService {

	private final DishRepository dishRepository;

	public DishService(DishRepository dishRepository) {
		this.dishRepository = dishRepository;
	}

	public DishResponse create(DishRequest request) {
		validate(request);
		Dish dish = new Dish(request.name().trim(), request.description(), request.price());
		Dish saved = dishRepository.save(dish);
		return DishResponse.from(saved);
	}

	public DishResponse getById(UUID id) {
		validate(id);
		return DishResponse.from(findById(id));
	}

	public List<DishResponse> getAll() {
		return dishRepository.findAll().stream().map(DishResponse::from).toList();
	}

	public DishResponse update(UUID id, DishRequest request) {
		validate(id);
		validate(request);
		Dish dish = findById(id);
		dish.setName(request.name().trim());
		dish.setDescription(request.description());
		dish.setPrice(request.price());
		return DishResponse.from(dishRepository.save(dish));
	}

	public void delete(UUID id) {
		validate(id);
		findById(id);
		dishRepository.deleteById(id);
	}

	private Dish findById(UUID id) {
		return dishRepository.findById(id).orElseThrow(DishNotFoundException::new);
	}

	private void validate(UUID id) {
		if (id == null) {
			throw new InvalidDishException("Dish ID is required");
		}
	}

	private void validate(DishRequest request) {
		if (request == null) {
			throw new InvalidDishException("Request body is required");
		}
		if (request.name() == null || request.name().trim().isEmpty()) {
			throw new InvalidDishException("Dish name is required");
		}
		if (request.price() == null) {
			throw new InvalidDishException("Dish price is required");
		}
		if (request.price().signum() < 0) {
			throw new InvalidDishException("Dish price cannot be negative");
		}
	}

}
