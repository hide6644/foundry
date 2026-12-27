package dev.foundry;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.JavaParameterizedType;
import com.tngtech.archunit.core.domain.JavaType;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import dev.foundry.domain.AuthToken;
import dev.foundry.domain.BaseAuditEntity;
import dev.foundry.domain.Role;
import jakarta.persistence.Entity;
import java.util.HashSet;
import java.util.Set;
import org.springframework.web.bind.annotation.RestController;

@AnalyzeClasses(packages = "dev.foundry", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    static final ArchRule controllersShouldNotDependOnRepositories = noClasses()
            .that().resideInAPackage("..controller..")
            .should().dependOnClassesThat().resideInAPackage("..repository..");

    @ArchTest
    static final ArchRule restControllersShouldNotExposeEntities = methods()
            .that().areDeclaredInClassesThat().areAnnotatedWith(RestController.class)
            .and().arePublic()
            .should(notExposeEntityTypes());

    @ArchTest
    static final ArchRule businessEntitiesShouldExtendBaseAuditEntity = classes()
            .that().resideInAPackage("..domain..")
            .and().areAnnotatedWith(Entity.class)
            .and().areNotAssignableTo(Role.class)
            .and().areNotAssignableTo(AuthToken.class)
            .should().beAssignableTo(BaseAuditEntity.class);

    @ArchTest
    static final ArchRule servicesShouldNotDependOnControllers = noClasses()
            .that().resideInAPackage("..service..")
            .should().dependOnClassesThat().resideInAPackage("..controller..");

    @ArchTest
    static final ArchRule domainShouldNotDependOnOuterLayers = noClasses()
            .that().resideInAPackage("..domain..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "..controller..",
                    "..service..",
                    "..repository..",
                    "..dto..",
                    "..security..",
                    "..mail..",
                    "..io..",
                    "..config.."
            );

    @ArchTest
    static final ArchRule coreLayersShouldBeFreeOfCycles = slices()
            .matching("dev.foundry.(controller|service|repository|domain)..")
            .should().beFreeOfCycles();

    private static ArchCondition<JavaMethod> notExposeEntityTypes() {
        return new ArchCondition<>("not accept or return JPA @Entity types") {
            @Override
            public void check(JavaMethod method, ConditionEvents events) {
                Set<JavaClass> entityTypes = new HashSet<>();
                collectEntityTypes(method.getReturnType(), entityTypes, new HashSet<>());
                for (JavaType paramType : method.getParameterTypes()) {
                    collectEntityTypes(paramType, entityTypes, new HashSet<>());
                }
                for (JavaClass entityType : entityTypes) {
                    String message = String.format(
                            "Method %s exposes @Entity type %s",
                            method.getFullName(),
                            entityType.getName()
                    );
                    events.add(SimpleConditionEvent.violated(method, message));
                }
            }
        };
    }

    private static void collectEntityTypes(
            JavaType type,
            Set<JavaClass> entityTypes,
            Set<JavaType> visited
    ) {
        if (type == null || !visited.add(type)) {
            return;
        }
        JavaClass raw = type.toErasure();
        if (raw.isAnnotatedWith(Entity.class)) {
            entityTypes.add(raw);
        }
        if (type instanceof JavaParameterizedType parameterized) {
            for (JavaType typeArg : parameterized.getActualTypeArguments()) {
                collectEntityTypes(typeArg, entityTypes, visited);
            }
        }
    }
}
