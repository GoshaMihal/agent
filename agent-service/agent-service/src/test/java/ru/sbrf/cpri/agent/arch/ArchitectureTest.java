package ru.sbrf.cpri.agent.arch;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;

/**
 * Правила зависимостей из документации (раздел «Правила зависимостей»): слои stack.md не нарушаются, задачи доменов видят
 * только контракты, обёртки клиентов и утилиты.
 */
@AnalyzeClasses(packages = "ru.sbrf.cpri.agent", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    static final ArchRule controllersDoNotTouchPersistence = noClasses().that().resideInAPackage("..controller..")
            .should().dependOnClassesThat().resideInAnyPackage("ru.sbrf.cpri.agent.repository..", "..domain.entity..", "..service.dao..");

    @ArchTest
    static final ArchRule entitiesStayBehindDaoServices = noClasses().that().resideOutsideOfPackages("..service.dao..", "..mapper..", "..repository..", "..domain.entity..")
            .should().dependOnClassesThat().resideInAPackage("..domain.entity..");

    @ArchTest
    static final ArchRule repositoriesAreUsedOnlyByDaoServices = noClasses().that().resideOutsideOfPackages("..service.dao..", "ru.sbrf.cpri.agent.repository..")
            .should().dependOnClassesThat().resideInAPackage("ru.sbrf.cpri.agent.repository..");

    @ArchTest
    static final ArchRule lowerLayersDoNotCallUpperOnes = noClasses().that().resideInAnyPackage("ru.sbrf.cpri.agent.repository..", "..service.dao..", "..mapper..")
            .should().dependOnClassesThat().resideInAnyPackage("..controller..", "..engine..", "..service.impl..");

    @ArchTest
    static final ArchRule engineDoesNotUseControllersOrRepositories = noClasses().that().resideInAPackage("..engine..")
            .should().dependOnClassesThat().resideInAnyPackage("..controller..", "ru.sbrf.cpri.agent.repository..", "..domain.entity..");

    @ArchTest
    static final ArchRule taskModulesSeeOnlyContractsClientWrappersAndUtilities = noClasses()
            .that().resideInAnyPackage("..task.inspection..", "..task.projectreport..", "..task.spi..", "..task.declarative..")
            .should().dependOnClassesThat().resideInAnyPackage("ru.sbrf.cpri.agent.repository..", "..service.dao..", "..kafka..", "..controller..", "..engine..",
                    "..domain.entity..", "..domain.dto..");

    @ArchTest
    static final ArchRule apiModuleIsIndependentOfImplementation = noClasses().that().resideInAPackage("..api..")
            .should().dependOnClassesThat().resideInAnyPackage("..engine..", "..service..", "..domain..", "..task..", "..kafka..");

    /** Значения оформляются обычными неизменяемыми классами (Lombok {@code @Value}, как в stack.md), а не записями. */
    @ArchTest
    static final ArchRule noRecords = noClasses().that().resideInAPackage("ru.sbrf.cpri.agent..")
            .should().beAssignableTo(Record.class);

    /** Классы движка видны остальному коду только через интерфейсы пакета engine. */
    @ArchTest
    static final ArchRule engineImplementationsAreUsedOnlyThroughInterfaces = noClasses().that().resideOutsideOfPackage("..engine.impl..")
            .should().dependOnClassesThat().resideInAPackage("..engine.impl..");

    @ArchTest
    static final ArchRule publicEngineImplementationsAreNamedImplAndImplementAnEngineInterface = classes()
            .that().resideInAPackage("..engine.impl..").and().areTopLevelClasses().and().arePublic()
            .should().haveSimpleNameEndingWith("Impl")
            .andShould(implementAnInterfaceOfTheEnginePackage());

    private static ArchCondition<JavaClass> implementAnInterfaceOfTheEnginePackage() {
        return new ArchCondition<>("implement an interface of the package ru.sbrf.cpri.agent.engine") {
            @Override
            public void check(JavaClass item, ConditionEvents events) {
                boolean implemented = item.getAllRawInterfaces().stream()
                        .anyMatch(i -> i.getPackageName().equals("ru.sbrf.cpri.agent.engine"));
                events.add(new SimpleConditionEvent(item, implemented, item.getName() + (implemented ? " implements" : " does not implement")
                        + " an interface of the engine package"));
            }
        };
    }
}
