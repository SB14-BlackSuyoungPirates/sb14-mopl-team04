package com.sprint.mopl.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTag;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// 모두의 플리(mopl) 실용 헥사고날(도메인 우선) 패키지 규칙 테스트 (중급프로젝트 monew 1팀 아이디어 반영)
// 실용 예외 허용:
// - application -> 자기 도메인 adapter.persistence 인터페이스 (JPA/QueryDSL Repository)
// - application·타 도메인 웹 DTO -> adapter.web.dto (타 도메인은 dto.response만)
// - global.config.SecurityConfig -> auth 도메인 (인증 필터·설정 조립)
// - adapter.messaging -> 타 도메인 application.event (이벤트 수신)
@ArchTag("architecture")
@AnalyzeClasses(packages = "com.sprint.mopl", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    private static final String ROOT = "com.sprint.mopl";
    private static final String SECURITY_CONFIG = ROOT + ".global.config.SecurityConfig";

    private static final Pattern DOMAIN_LAYER =
            Pattern.compile(
                    "^"
                            + Pattern.quote(ROOT)
                            + "\\.([a-z]+)\\.(domain|application|adapter)(\\..*)?$");

    @ArchTest
    static final ArchRule WEB_ADAPTER_DOES_NOT_USE_OUTBOUND_ADAPTER =
            noClasses()
                    .that()
                    .resideInAPackage(ROOT + "..adapter.web..")
                    .should()
                    .dependOnClassesThat()
                    .resideInAnyPackage(
                            ROOT + "..adapter.persistence..",
                            ROOT + "..adapter.crypto..",
                            ROOT + "..adapter.external..",
                            ROOT + "..adapter.messaging..",
                            ROOT + "..adapter.storage..")
                    .because("웹 계층(컨트롤러·DTO)은 영속성·외부 어댑터를 직접 부르지 않고 UseCase를 거쳐야 해요")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule DOMAIN_DOES_NOT_KNOW_ADAPTER_OR_APPLICATION =
            noClasses()
                    .that()
                    .resideInAPackage(ROOT + "..domain..")
                    .should()
                    .dependOnClassesThat()
                    .resideInAnyPackage(ROOT + "..adapter..", ROOT + "..application..")
                    .because("도메인(엔티티·예외)은 가장 안쪽 층이라 application·adapter를 몰라야 해요")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule GLOBAL_DOES_NOT_KNOW_DOMAIN_CODE =
            classes()
                    .that()
                    .resideInAPackage(ROOT + ".global..")
                    .should(onlyAllowSecurityConfigToDependOnAuth())
                    .because(
                            "global은 공통 코드라 특정 도메인에 기대면 안 돼요 (단, SecurityConfig가 auth 도메인 인증 필터·설정을 연결하는 경우는 허용)")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule APPLICATION_ADAPTER_BOUNDARY =
            classes()
                    .that()
                    .resideInAPackage(ROOT + "..application..")
                    .should(onlyUseAllowedAdapters())
                    .because(
                            "application은 자기 도메인의 persistence 인터페이스와 웹 DTO(타 도메인은 response DTO) 외의 adapter에 기대면 안 돼요")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule WEB_CONTROLLER_USES_ONLY_OWN_PROVIDED_USECASE =
            classes()
                    .that()
                    .resideInAPackage(ROOT + "..adapter.web..")
                    .and()
                    .resideOutsideOfPackage(ROOT + "..adapter.web.dto..")
                    .should(onlyUseOwnApplication(true, false))
                    .because("컨트롤러는 자기 도메인의 UseCase(application.provided)만 불러야 해요")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule OUTBOUND_ADAPTER_USES_ONLY_OWN_APPLICATION =
            classes()
                    .that()
                    .resideInAnyPackage(
                            ROOT + "..adapter.persistence..",
                            ROOT + "..adapter.crypto..",
                            ROOT + "..adapter.external..",
                            ROOT + "..adapter.messaging..",
                            ROOT + "..adapter.storage..")
                    .should(onlyUseOwnApplication(false, true))
                    .because(
                            "외부·영속성 어댑터는 자기 도메인의 application 포트만 구현·사용해야 해요 (단, adapter.messaging의 타 도메인 application.event 수신은 허용)")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule OTHER_DOMAINS_ONLY_THROUGH_PUBLIC_BOUNDARY =
            classes()
                    .that()
                    .resideInAPackage(ROOT + "..application..")
                    .should(callOtherDomainsOnlyThroughProvidedOrEvents())
                    .because("다른 도메인의 서비스 구현체나 required 포트에 직접 기대면 그 도메인 내부가 바뀔 때 같이 깨져요")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule NO_CYCLES_BETWEEN_APPLICATION_DOMAINS =
            slices().matching(ROOT + ".(*).application..")
                    .should()
                    .beFreeOfCycles()
                    .because("도메인 서비스끼리 서로 부르는 순환이 생기면 한쪽을 고칠 때 다른 쪽까지 같이 깨져요")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule NO_CYCLES_BETWEEN_DOMAIN_PACKAGES =
            slices().matching(ROOT + ".(*).domain..")
                    .should()
                    .beFreeOfCycles()
                    .because("도메인 엔티티끼리 순환하면 저장·삭제 순서가 꼬이기 쉬워요")
                    .allowEmptyShould(true);

    private static Optional<String> domainOf(JavaClass javaClass) {
        Matcher m = DOMAIN_LAYER.matcher(javaClass.getPackageName());
        if (!m.matches() || "global".equals(m.group(1))) {
            return Optional.empty();
        }
        return Optional.of(m.group(1));
    }

    private static Optional<String> layerOf(JavaClass javaClass) {
        Matcher m = DOMAIN_LAYER.matcher(javaClass.getPackageName());
        if (!m.matches() || "global".equals(m.group(1))) {
            return Optional.empty();
        }
        return Optional.of(m.group(2));
    }

    private static ArchCondition<JavaClass> onlyUseAllowedAdapters() {
        return new ArchCondition<>("허용된 adapter(자기 persistence 인터페이스, 웹 DTO)만 사용") {
            @Override
            public void check(JavaClass origin, ConditionEvents events) {
                Optional<String> own = domainOf(origin);
                if (own.isEmpty()) {
                    return;
                }
                for (Dependency dependency : origin.getDirectDependenciesFromSelf()) {
                    JavaClass target = dependency.getTargetClass();
                    if (!"adapter".equals(layerOf(target).orElse(""))) {
                        continue;
                    }
                    String targetDomain = domainOf(target).orElse("");
                    String pkg = target.getPackageName();
                    String targetBase = ROOT + "." + targetDomain + ".adapter";

                    boolean sameDomain = own.get().equals(targetDomain);
                    boolean ownPersistenceInterface =
                            sameDomain
                                    && pkg.startsWith(targetBase + ".persistence")
                                    && target.isInterface();
                    boolean ownWebDto = sameDomain && pkg.startsWith(targetBase + ".web.dto");
                    boolean sharedResponseDto =
                            !sameDomain && pkg.startsWith(targetBase + ".web.dto.response");

                    if (!(ownPersistenceInterface || ownWebDto || sharedResponseDto)) {
                        events.add(
                                SimpleConditionEvent.violated(
                                        dependency, dependency.getDescription()));
                    }
                }
            }
        };
    }

    private static boolean isInPackage(String pkg, String prefix) {
        return pkg.equals(prefix) || pkg.startsWith(prefix + ".");
    }

    private static ArchCondition<JavaClass> onlyAllowSecurityConfigToDependOnAuth() {
        return new ArchCondition<>("도메인 코드에 의존하지 않음 (SecurityConfig -> auth 도메인 제외)") {
            @Override
            public void check(JavaClass origin, ConditionEvents events) {
                boolean isSecurityConfig =
                        SECURITY_CONFIG.equals(origin.getName())
                                || origin.getName().startsWith(SECURITY_CONFIG + "$");
                for (Dependency dependency : origin.getDirectDependenciesFromSelf()) {
                    JavaClass target = dependency.getTargetClass();
                    Optional<String> targetDomain = domainOf(target);
                    if (targetDomain.isEmpty()) {
                        continue;
                    }
                    if (isSecurityConfig && "auth".equals(targetDomain.get())) {
                        continue;
                    }
                    events.add(
                            SimpleConditionEvent.violated(dependency, dependency.getDescription()));
                }
            }
        };
    }

    private static ArchCondition<JavaClass> onlyUseOwnApplication(
            boolean providedOnly, boolean allowMessagingEvents) {
        String description =
                providedOnly ? "자기 도메인의 application.provided만 사용" : "자기 도메인의 application만 사용";
        return new ArchCondition<>(description) {
            @Override
            public void check(JavaClass origin, ConditionEvents events) {
                Optional<String> own = domainOf(origin);
                if (own.isEmpty()) {
                    return;
                }
                boolean isMessagingAdapter =
                        isInPackage(
                                origin.getPackageName(),
                                ROOT + "." + own.get() + ".adapter.messaging");
                for (Dependency dependency : origin.getDirectDependenciesFromSelf()) {
                    JavaClass target = dependency.getTargetClass();
                    if (!"application".equals(layerOf(target).orElse(""))) {
                        continue;
                    }
                    String targetDomain = domainOf(target).orElse("");
                    String targetPkg = target.getPackageName();
                    boolean sameDomain = own.get().equals(targetDomain);
                    boolean provided =
                            isInPackage(
                                    targetPkg, ROOT + "." + targetDomain + ".application.provided");
                    boolean crossDomainEvent =
                            !sameDomain
                                    && allowMessagingEvents
                                    && isMessagingAdapter
                                    && isInPackage(
                                            targetPkg,
                                            ROOT + "." + targetDomain + ".application.event");
                    if ((!sameDomain && !crossDomainEvent) || (providedOnly && !provided)) {
                        events.add(
                                SimpleConditionEvent.violated(
                                        dependency, dependency.getDescription()));
                    }
                }
            }
        };
    }

    private static ArchCondition<JavaClass> callOtherDomainsOnlyThroughProvidedOrEvents() {
        return new ArchCondition<>("다른 도메인의 application은 provided 또는 event만 사용") {
            @Override
            public void check(JavaClass origin, ConditionEvents events) {
                Optional<String> own = domainOf(origin);
                if (own.isEmpty()) {
                    return;
                }
                for (Dependency dependency : origin.getDirectDependenciesFromSelf()) {
                    JavaClass target = dependency.getTargetClass();
                    if (!"application".equals(layerOf(target).orElse(""))) {
                        continue;
                    }
                    String targetDomain = domainOf(target).orElse("");
                    if (targetDomain.isEmpty() || own.get().equals(targetDomain)) {
                        continue;
                    }
                    String pkg = target.getPackageName();
                    String base = ROOT + "." + targetDomain + ".application";
                    boolean provided = pkg.startsWith(base + ".provided");
                    boolean event = pkg.startsWith(base + ".event");
                    if (!(provided || event)) {
                        events.add(
                                SimpleConditionEvent.violated(
                                        dependency, dependency.getDescription()));
                    }
                }
            }
        };
    }
}
