package com.ebr.simulation.config;

import com.ebr.simulation.audit.service.AuditService;
import com.ebr.simulation.auth.entity.Role;
import com.ebr.simulation.auth.entity.RoleName;
import com.ebr.simulation.auth.entity.User;
import com.ebr.simulation.auth.repository.RoleRepository;
import com.ebr.simulation.auth.repository.UserRepository;
import com.ebr.simulation.common.time.ServerClock;
import com.ebr.simulation.recipe.entity.MasterRecipe;
import com.ebr.simulation.recipe.entity.MasterStep;
import com.ebr.simulation.recipe.entity.RecipeStatus;
import com.ebr.simulation.recipe.repository.MasterRecipeRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class DemoDataInitializer implements ApplicationRunner {

    public static final String DEMO_PASSWORD = "Demo123!";

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final MasterRecipeRepository recipeRepository;
    private final PasswordEncoder passwordEncoder;
    private final ServerClock serverClock;
    private final AuditService auditService;

    public DemoDataInitializer(
            UserRepository userRepository,
            RoleRepository roleRepository,
            MasterRecipeRepository recipeRepository,
            PasswordEncoder passwordEncoder,
            ServerClock serverClock,
            AuditService auditService
    ) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.recipeRepository = recipeRepository;
        this.passwordEncoder = passwordEncoder;
        this.serverClock = serverClock;
        this.auditService = auditService;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        User qa = seedUsers();
        seedSampleRecipe(qa);
    }

    private User seedUsers() {
        if (userRepository.count() > 0) {
            return userRepository.findByUsername("qa1").orElseThrow();
        }
        Instant now = serverClock.now();
        Role operator = roleRepository.getReferenceById(RoleName.OPERATOR);
        Role supervisor = roleRepository.getReferenceById(RoleName.SUPERVISOR);
        Role qaRole = roleRepository.getReferenceById(RoleName.QA);
        String hash = passwordEncoder.encode(DEMO_PASSWORD);

        User operatorUser = newUser("operator1", "Operator One", hash, now);
        operatorUser.addRole(operator);
        User supervisorUser = newUser("supervisor1", "Supervisor One", hash, now);
        supervisorUser.addRole(supervisor);
        User qaUser = newUser("qa1", "QA One", hash, now);
        qaUser.addRole(qaRole);

        userRepository.save(operatorUser);
        userRepository.save(supervisorUser);
        return userRepository.save(qaUser);
    }

    private void seedSampleRecipe(User qa) {
        if (recipeRepository.findByProductNameAndVersion("Paracetamol 500 mg Tablet", 1).isPresent()) {
            return;
        }
        Instant now = serverClock.now();
        MasterRecipe recipe = new MasterRecipe(
                UUID.randomUUID(),
                "Paracetamol 500 mg Tablet",
                1,
                RecipeStatus.DRAFT,
                qa.getId(),
                now
        );
        recipe.addStep(step(recipe, 1, now, qa.getId(),
                "Dispensing: weigh API and excipients against the bill of materials and verify material identity and lot numbers.",
                true, "API weight", "g", "498.000", "502.000"));
        recipe.addStep(step(recipe, 2, now, qa.getId(),
                "Mixing: blend dispensed materials in the bin blender for the specified time.",
                true, "Blend time", "min", "10.000", "15.000"));
        recipe.addStep(step(recipe, 3, now, qa.getId(),
                "Granulation: wet-granulate the blend and dry to the target loss on drying.",
                true, "LOD", "%", "1.000", "3.000"));
        recipe.addStep(step(recipe, 4, now, qa.getId(),
                "Compression: compress granules into tablets and perform in-process tablet weight check.",
                true, "Tablet weight", "mg", "475.000", "525.000"));
        recipe.addStep(step(recipe, 5, now, qa.getId(),
                "Coating: apply aqueous film coat to core tablets.",
                true, "Weight gain", "%", "2.000", "4.000"));
        recipe.addStep(step(recipe, 6, now, qa.getId(),
                "Packaging: pack coated tablets into blister packs and labeled cartons. Verify pack count.",
                true, "Tablets per blister", "count", "10.000", "10.000"));
        MasterRecipe saved = recipeRepository.save(recipe);
        auditService.record(
                qa.getId(),
                "RECIPE_CREATED",
                "MASTER_RECIPE",
                saved.getId(),
                null,
                saved.getProductName() + " v" + saved.getVersion(),
                "Sample master recipe seeded"
        );
    }

    private User newUser(String username, String fullName, String passwordHash, Instant now) {
        UUID id = UUID.randomUUID();
        return new User(id, username, passwordHash, fullName, true, id, now);
    }

    private MasterStep step(
            MasterRecipe recipe,
            int number,
            Instant now,
            UUID createdBy,
            String instruction,
            boolean requiresMeasurement,
            String parameterName,
            String unit,
            String lower,
            String upper
    ) {
        return new MasterStep(
                UUID.randomUUID(),
                recipe,
                number,
                instruction,
                requiresMeasurement,
                parameterName,
                unit,
                new BigDecimal(lower),
                new BigDecimal(upper),
                createdBy,
                now
        );
    }
}
