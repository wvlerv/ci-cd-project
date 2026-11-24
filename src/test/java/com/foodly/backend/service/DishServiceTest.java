package com.foodly.backend.service;

import com.foodly.backend.dto.DishRequest;
import com.foodly.backend.dto.DishResponse;
import com.foodly.backend.entity.Dish;
import com.foodly.backend.exception.DishNotFoundException;
import com.foodly.backend.exception.InvalidDishException;
import com.foodly.backend.repository.DishRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DishServiceTest {

	@Mock
	private DishRepository dishRepository;

	@InjectMocks
	private DishService dishService;

	@Test
	void createDishGeneratesId() {
		DishRequest request = new DishRequest("Pizza", "Margherita", new BigDecimal("10.50"));
		UUID id = UUID.randomUUID();
		when(dishRepository.save(any(Dish.class))).thenAnswer(invocation -> {
			Dish dish = invocation.getArgument(0);
			dish.setId(id);
			return dish;
		});

		DishResponse result = dishService.create(request);

		assertEquals(id, result.id());
		assertEquals("Pizza", result.name());
	}

	@Test
	void getDishById() {
		UUID id = UUID.randomUUID();
		Dish dish = new Dish("Pizza", "Margherita", new BigDecimal("10.50"));
		dish.setId(id);
		when(dishRepository.findById(id)).thenReturn(Optional.of(dish));

		DishResponse result = dishService.getById(id);

		assertEquals(id, result.id());
		assertEquals("Pizza", result.name());
	}

	@Test
	void getAllDishes() {
		Dish pizza = new Dish("Pizza", "Margherita", new BigDecimal("10.50"));
		Dish pasta = new Dish("Pasta", "Tomato pasta", new BigDecimal("8.50"));
		when(dishRepository.findAll()).thenReturn(List.of(pizza, pasta));

		List<DishResponse> result = dishService.getAll();

		assertEquals(2, result.size());
	}

	@Test
	void updateDish() {
		UUID id = UUID.randomUUID();
		Dish existing = new Dish("Pizza", "Old description", new BigDecimal("10.50"));
		existing.setId(id);
		DishRequest request = new DishRequest("Pasta", "Tomato pasta", new BigDecimal("8.50"));
		when(dishRepository.findById(id)).thenReturn(Optional.of(existing));
		when(dishRepository.save(existing)).thenReturn(existing);

		DishResponse result = dishService.update(id, request);

		assertEquals(id, result.id());
		assertEquals("Pasta", result.name());
		assertEquals("Tomato pasta", result.description());
		assertEquals(new BigDecimal("8.50"), result.price());
	}

	@Test
	void deleteDish() {
		UUID id = UUID.randomUUID();
		Dish dish = new Dish("Pizza", "Margherita", new BigDecimal("10.50"));
		dish.setId(id);
		when(dishRepository.findById(id)).thenReturn(Optional.of(dish));

		dishService.delete(id);

		verify(dishRepository).deleteById(id);
	}

	@Test
	void getMissingDishThrowsNotFound() {
		UUID id = UUID.randomUUID();
		when(dishRepository.findById(id)).thenReturn(Optional.empty());

		assertThrows(DishNotFoundException.class, () -> dishService.getById(id));
	}

	@Test
	void createRejectsBlankName() {
		DishRequest request = new DishRequest("  ", "Description", new BigDecimal("10.00"));

		assertThrows(InvalidDishException.class, () -> dishService.create(request));
	}

	@Test
	void createRejectsMissingPrice() {
		DishRequest request = new DishRequest("Pizza", "Description", null);

		assertThrows(InvalidDishException.class, () -> dishService.create(request));
	}

	@Test
	void createRejectsNegativePrice() {
		DishRequest request = new DishRequest("Pizza", "Description", new BigDecimal("-1.00"));

		assertThrows(InvalidDishException.class, () -> dishService.create(request));
	}

	@Test
	void getRejectsNullId() {
		assertThrows(InvalidDishException.class, () -> dishService.getById(null));
	}

}
