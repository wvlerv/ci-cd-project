package com.foodly.backend.controller;

import com.foodly.backend.dto.DishRequest;
import com.foodly.backend.dto.DishResponse;
import com.foodly.backend.service.DishService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/dishes")
public class DishController {

	private final DishService dishService;

	public DishController(DishService dishService) {
		this.dishService = dishService;
	}

	@PostMapping
	public ResponseEntity<DishResponse> create(@RequestBody DishRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED).body(dishService.create(request));
	}

	@GetMapping
	public List<DishResponse> getAll() {
		return dishService.getAll();
	}

	@GetMapping("/{id}")
	public DishResponse getById(@PathVariable UUID id) {
		return dishService.getById(id);
	}

	@PutMapping("/{id}")
	public DishResponse update(@PathVariable UUID id, @RequestBody DishRequest request) {
		return dishService.update(id, request);
	}

	@DeleteMapping("/{id}")
	public ResponseEntity<Void> delete(@PathVariable UUID id) {
		dishService.delete(id);
		return ResponseEntity.noContent().build();
	}

}
