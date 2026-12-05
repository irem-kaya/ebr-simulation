package com.ebr.simulation.recipe.service;

import com.ebr.simulation.audit.service.AuditService;
import com.ebr.simulation.common.exception.ApiException;
import com.ebr.simulation.common.security.CurrentUser;
import com.ebr.simulation.common.time.ServerClock;
import com.ebr.simulation.recipe.dto.CreateRecipeRequest;
import com.ebr.simulation.recipe.dto.RecipeResponse;
import com.ebr.simulation.recipe.dto.RecipeStepRequest;
import com.ebr.simulation.recipe.dto.UpdateRecipeRequest;
import com.ebr.simulation.recipe.entity.MasterRecipe;
import com.ebr.simulation.recipe.entity.MasterStep;
import com.ebr.simulation.recipe.entity.RecipeStatus;
import com.ebr.simulation.recipe.repository.MasterRecipeRepository;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RecipeService {

    private final MasterRecipeRepository recipeRepository;
    private final RecipeMapper recipeMapper;
    private final AuditService auditService;
    private final ServerClock serverClock;

    public RecipeService(
            MasterRecipeRepository recipeRepository,
            RecipeMapper recipeMapper,
            AuditService auditService,
            ServerClock serverClock
    ) {
        this.recipeRepository = recipeRepository;
        this.recipeMapper = recipeMapper;
        this.auditService = auditService;
        this.serverClock = serverClock;
    }

    @Transactional
    public RecipeResponse create(CreateRecipeRequest request, CurrentUser actor) {
        validateUniqueProductVersion(request.productName(), request.version(), null);
        validateSteps(request.steps());
        Instant now = serverClock.now();
        MasterRecipe recipe = new MasterRecipe(
                UUID.randomUUID(),
                request.productName().trim(),
                request.version(),
                RecipeStatus.DRAFT,
                actor.id(),
                now
        );
        addSteps(recipe, request.steps(), actor.id(), now);
        MasterRecipe saved = recipeRepository.save(recipe);
        auditService.record(
                actor.id(),
                "RECIPE_CREATED",
                "MASTER_RECIPE",
                saved.getId(),
                null,
                saved.getProductName() + " v" + saved.getVersion(),
                "Master recipe created in DRAFT status"
        );
        return recipeMapper.toResponse(saved);
    }

    @Transactional
    public RecipeResponse update(UUID recipeId, UpdateRecipeRequest request, CurrentUser actor) {
        MasterRecipe recipe = getRecipe(recipeId);
        assertDraft(recipe);
        validateUniqueProductVersion(request.productName(), request.version(), recipeId);
        validateSteps(request.steps());
        String oldValue = recipe.getProductName() + " v" + recipe.getVersion();
        Instant now = serverClock.now();
        recipe.setProductName(request.productName().trim());
        recipe.setVersion(request.version());
        recipe.replaceSteps(request.steps().stream()
                .map(step -> toStep(recipe, step, actor.id(), now))
                .toList());
        auditService.record(
                actor.id(),
                "RECIPE_UPDATED",
                "MASTER_RECIPE",
                recipe.getId(),
                oldValue,
                recipe.getProductName() + " v" + recipe.getVersion(),
                "Draft master recipe updated"
        );
        return recipeMapper.toResponse(recipe);
    }

    @Transactional
    public RecipeResponse approve(UUID recipeId, CurrentUser actor) {
        assertQaRole();
        MasterRecipe recipe = getRecipe(recipeId);
        if (recipe.isApproved()) {
            throw new ApiException(HttpStatus.CONFLICT, "Recipe is already approved");
        }
        String oldStatus = recipe.getStatus().name();
        recipe.approve(actor.id(), serverClock.now());
        auditService.record(
                actor.id(),
                "RECIPE_APPROVED",
                "MASTER_RECIPE",
                recipe.getId(),
                oldStatus,
                RecipeStatus.APPROVED.name(),
                "Master recipe approved"
        );
        return recipeMapper.toResponse(recipe);
    }

    @Transactional(readOnly = true)
    public RecipeResponse getById(UUID recipeId) {
        return recipeMapper.toResponse(getRecipe(recipeId));
    }

    @Transactional(readOnly = true)
    public List<RecipeResponse> list() {
        return recipeRepository.findAll().stream().map(recipeMapper::toResponse).toList();
    }

    private MasterRecipe getRecipe(UUID recipeId) {
        return recipeRepository.findWithStepsById(recipeId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Recipe not found"));
    }

    private void assertDraft(MasterRecipe recipe) {
        if (recipe.isApproved()) {
            throw new ApiException(HttpStatus.CONFLICT, "Approved recipes cannot be edited");
        }
    }

    private void assertQaRole() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        boolean isQa = authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_QA".equals(authority.getAuthority()));
        if (!isQa) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only QA can approve a recipe");
        }
    }

    private void validateUniqueProductVersion(String productName, int version, UUID currentId) {
        boolean exists = currentId == null
                ? recipeRepository.existsByProductNameAndVersion(productName.trim(), version)
                : recipeRepository.existsByProductNameAndVersionAndIdNot(productName.trim(), version, currentId);
        if (exists) {
            throw new ApiException(HttpStatus.CONFLICT, "A recipe with this product name and version already exists");
        }
    }

    private void addSteps(MasterRecipe recipe, List<RecipeStepRequest> steps, UUID createdBy, Instant createdAt) {
        steps.stream()
                .map(step -> toStep(recipe, step, createdBy, createdAt))
                .forEach(recipe::addStep);
    }

    private MasterStep toStep(MasterRecipe recipe, RecipeStepRequest request, UUID createdBy, Instant createdAt) {
        return new MasterStep(
                UUID.randomUUID(),
                recipe,
                request.stepNumber(),
                request.instruction().trim(),
                request.requiresMeasurement(),
                blankToNull(request.parameterName()),
                blankToNull(request.unit()),
                request.lowerLimit(),
                request.upperLimit(),
                createdBy,
                createdAt
        );
    }

    private void validateSteps(List<RecipeStepRequest> steps) {
        Set<Integer> numbers = new HashSet<>();
        for (RecipeStepRequest step : steps) {
            if (!numbers.add(step.stepNumber())) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Step numbers must be unique");
            }
            if (Boolean.TRUE.equals(step.requiresMeasurement())) {
                if (step.parameterName() == null || step.parameterName().isBlank()) {
                    throw new ApiException(HttpStatus.BAD_REQUEST, "Measurement steps require a parameter name");
                }
                if (step.unit() == null || step.unit().isBlank()) {
                    throw new ApiException(HttpStatus.BAD_REQUEST, "Measurement steps require a unit");
                }
            }
        }
    }

    private String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
