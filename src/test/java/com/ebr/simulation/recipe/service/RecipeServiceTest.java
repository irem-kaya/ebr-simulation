package com.ebr.simulation.recipe.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ebr.simulation.audit.service.AuditService;
import com.ebr.simulation.common.exception.ApiException;
import com.ebr.simulation.common.security.CurrentUser;
import com.ebr.simulation.common.time.ServerClock;
import com.ebr.simulation.recipe.dto.CreateRecipeRequest;
import com.ebr.simulation.recipe.dto.RecipeStepRequest;
import com.ebr.simulation.recipe.dto.UpdateRecipeRequest;
import com.ebr.simulation.recipe.entity.MasterRecipe;
import com.ebr.simulation.recipe.entity.RecipeStatus;
import com.ebr.simulation.recipe.repository.MasterRecipeRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

@ExtendWith(MockitoExtension.class)
class RecipeServiceTest {

    @Mock
    private MasterRecipeRepository recipeRepository;
    @Mock
    private AuditService auditService;
    @Mock
    private ServerClock serverClock;

    private RecipeService recipeService;
    private CurrentUser qaUser;
    private Instant now;

    @BeforeEach
    void setUp() {
        recipeService = new RecipeService(recipeRepository, new RecipeMapper(), auditService, serverClock);
        qaUser = new CurrentUser(UUID.randomUUID(), "qa1");
        now = Instant.parse("2026-01-02T10:00:00Z");
        lenient().when(serverClock.now()).thenReturn(now);
        authenticate("ROLE_QA");
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void createPersistsDraftRecipeAndWritesAudit() {
        when(recipeRepository.existsByProductNameAndVersion("Ibuprofen 200 mg Tablet", 1)).thenReturn(false);
        when(recipeRepository.save(any(MasterRecipe.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var response = recipeService.create(sampleCreateRequest(), qaUser);

        assertThat(response.status()).isEqualTo(RecipeStatus.DRAFT);
        assertThat(response.productName()).isEqualTo("Ibuprofen 200 mg Tablet");
        assertThat(response.steps()).hasSize(1);
        assertThat(response.createdBy()).isEqualTo(qaUser.id());
        assertThat(response.createdAt()).isEqualTo(now);
        verify(auditService).record(
                eq(qaUser.id()),
                eq("RECIPE_CREATED"),
                eq("MASTER_RECIPE"),
                any(UUID.class),
                isNull(),
                eq("Ibuprofen 200 mg Tablet v1"),
                eq("Master recipe created in DRAFT status")
        );
    }

    @Test
    void approveSetsApprovedByAndWritesAudit() {
        MasterRecipe recipe = draftRecipe();
        when(recipeRepository.findWithStepsById(recipe.getId())).thenReturn(Optional.of(recipe));

        var response = recipeService.approve(recipe.getId(), qaUser);

        assertThat(response.status()).isEqualTo(RecipeStatus.APPROVED);
        assertThat(response.approvedBy()).isEqualTo(qaUser.id());
        assertThat(response.approvedAt()).isEqualTo(now);
        verify(auditService).record(
                eq(qaUser.id()),
                eq("RECIPE_APPROVED"),
                eq("MASTER_RECIPE"),
                eq(recipe.getId()),
                eq("DRAFT"),
                eq("APPROVED"),
                eq("Master recipe approved")
        );
    }

    @Test
    void operatorCannotApproveRecipe() {
        authenticate("ROLE_OPERATOR");
        MasterRecipe recipe = draftRecipe();

        assertThatThrownBy(() -> recipeService.approve(recipe.getId(), qaUser))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void approvedRecipeCannotBeEdited() {
        MasterRecipe recipe = draftRecipe();
        recipe.approve(qaUser.id(), now);
        when(recipeRepository.findWithStepsById(recipe.getId())).thenReturn(Optional.of(recipe));

        UpdateRecipeRequest request = new UpdateRecipeRequest(
                recipe.getProductName(),
                recipe.getVersion(),
                List.of(sampleStep())
        );

        assertThatThrownBy(() -> recipeService.update(recipe.getId(), request, qaUser))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException api = (ApiException) ex;
                    assertThat(api.getStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(api.getMessage()).isEqualTo("Approved recipes cannot be edited");
                });
    }

    @Test
    void saveCapturesCreatedByFromActor() {
        when(recipeRepository.existsByProductNameAndVersion(any(), any(Integer.class))).thenReturn(false);
        when(recipeRepository.save(any(MasterRecipe.class))).thenAnswer(invocation -> invocation.getArgument(0));

        recipeService.create(sampleCreateRequest(), qaUser);

        ArgumentCaptor<MasterRecipe> captor = ArgumentCaptor.forClass(MasterRecipe.class);
        verify(recipeRepository).save(captor.capture());
        assertThat(captor.getValue().getCreatedBy()).isEqualTo(qaUser.id());
    }

    private CreateRecipeRequest sampleCreateRequest() {
        return new CreateRecipeRequest("Ibuprofen 200 mg Tablet", 1, List.of(sampleStep()));
    }

    private RecipeStepRequest sampleStep() {
        return new RecipeStepRequest(
                1,
                "Dispense API",
                true,
                "API weight",
                "g",
                new BigDecimal("198.000"),
                new BigDecimal("202.000")
        );
    }

    private MasterRecipe draftRecipe() {
        return new MasterRecipe(
                UUID.randomUUID(),
                "Paracetamol 500 mg Tablet",
                1,
                RecipeStatus.DRAFT,
                qaUser.id(),
                now
        );
    }

    private void authenticate(String role) {
        UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                "user",
                "n/a",
                List.of(new SimpleGrantedAuthority(role))
        );
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }
}
