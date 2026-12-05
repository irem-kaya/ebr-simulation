package com.ebr.simulation.recipe.controller;

import com.ebr.simulation.common.security.SecurityUtils;
import com.ebr.simulation.recipe.dto.CreateRecipeRequest;
import com.ebr.simulation.recipe.dto.RecipeResponse;
import com.ebr.simulation.recipe.dto.UpdateRecipeRequest;
import com.ebr.simulation.recipe.service.RecipeService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/recipes")
public class RecipeController {

    private final RecipeService recipeService;

    public RecipeController(RecipeService recipeService) {
        this.recipeService = recipeService;
    }

    @PostMapping
    public ResponseEntity<RecipeResponse> create(@Valid @RequestBody CreateRecipeRequest request) {
        RecipeResponse created = recipeService.create(request, SecurityUtils.requireCurrentUser());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{id}")
    public RecipeResponse update(@PathVariable UUID id, @Valid @RequestBody UpdateRecipeRequest request) {
        return recipeService.update(id, request, SecurityUtils.requireCurrentUser());
    }

    @PostMapping("/{id}/approve")
    public RecipeResponse approve(@PathVariable UUID id) {
        return recipeService.approve(id, SecurityUtils.requireCurrentUser());
    }

    @GetMapping("/{id}")
    public RecipeResponse get(@PathVariable UUID id) {
        return recipeService.getById(id);
    }

    @GetMapping
    public List<RecipeResponse> list() {
        return recipeService.list();
    }
}
