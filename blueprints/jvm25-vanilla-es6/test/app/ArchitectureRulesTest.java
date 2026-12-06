package app;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.fields;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noMethods;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import app.core.common.Pii;
import app.core.common.Secret;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaField;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reusable ArchUnit suite enforcing DMMF + FCIS + Hexagonal + Confidentiality + Glossary rules.
 *
 * <p>For brownfield adoption, wrap any rule in {@code FreezingArchRule.freeze(rule)} to ratchet
 * legacy debt while enforcing 100% compliance on all new code.
 */
@AnalyzeClasses(packages = "app", importOptions = ImportOption.DoNotIncludeTests.class)
public class ArchitectureRulesTest {

    private static final Pattern AVOID_LINE = Pattern.compile("(?m)^-\\s+\\*\\*Avoid:\\*\\*\\s*(.+)$");
    private static final List<String> SENSITIVE_FIELD_TOKENS =
            List.of("secret", "password", "passwd", "apikey", "token", "ssn", "email");

    // 1. FCIS Purity: core/ has zero I/O, zero clocks, zero logging, zero outward dependencies.
    @ArchTest
    static final ArchRule coreHasZeroForbiddenDependencies = noClasses()
            .that()
            .resideInAPackage("..core..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage(
                    "..shell..",
                    "..platform..",
                    "..cli..",
                    "..web..",
                    "..tui..",
                    "java.io..",
                    "java.net..",
                    "java.nio.channels..",
                    "java.nio.file..",
                    "java.util.logging..",
                    "org.slf4j..");

    @ArchTest
    static final ArchRule coreNeverCallsAmbientClocksOrEnv = noClasses()
            .that()
            .resideInAPackage("..core..")
            .should()
            .callMethod(Instant.class, "now")
            .orShould()
            .callMethod(System.class, "currentTimeMillis")
            .orShould()
            .callMethod(System.class, "nanoTime")
            .orShould()
            .callMethod(System.class, "getenv")
            .orShould()
            .callMethod(System.class, "getenv", String.class)
            .orShould()
            .callMethod(Math.class, "random");

    @ArchTest
    static final ArchRule coreFieldsAreImmutable = fields()
            .that()
            .areDeclaredInClassesThat()
            .resideInAPackage("..core..")
            .and()
            .doNotHaveModifier(com.tngtech.archunit.core.domain.JavaModifier.SYNTHETIC)
            .should()
            .beFinal();

    // 2. Hexagonal Layering
    @ArchTest
    static final ArchRule shellNeverDependsOnAdaptersOrConsole = noClasses()
            .that()
            .resideInAPackage("..shell..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("..platform..", "..cli..", "..web..", "..tui..");

    @ArchTest
    static final ArchRule platformOnlyDependsOnPortsAndCore = noClasses()
            .that()
            .resideInAPackage("..platform..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("..cli..", "..web..", "..tui..");

    // 3. Bounded Context Isolation (sibling subdomains under core/* excluding core.common)
    @ArchTest
    static final ArchRule coreSubdomainsAreFreeOfCycles = slices()
            .matching("..core.(*)..")
            .should()
            .beFreeOfCycles();

    // 4. Algebraic Modeling: no Optional parameters or checked exceptions in core/
    @ArchTest
    static final ArchRule coreMethodsAvoidOptionalParameters = noMethods()
            .that()
            .areDeclaredInClassesThat()
            .resideInAPackage("..core..")
            .should()
            .haveRawParameterTypes(Optional.class);

    @ArchTest
    static final ArchRule coreMethodsDoNotDeclareCheckedExceptions = noMethods()
            .that()
            .areDeclaredInClassesThat()
            .resideInAPackage("..core..")
            .should()
            .declareThrowableOfType(Exception.class);

    // 5. Narrow Ports: every method on shell/ports/* interfaces must have an active caller in shell/
    @ArchTest
    static final ArchRule portMethodsHaveActiveShellCallers = com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods()
            .that()
            .areDeclaredInClassesThat()
            .resideInAPackage("..shell.ports..")
            .and()
            .arePublic()
            .should(new ArchCondition<>("be called by at least one class in ..shell..") {
                @Override
                public void check(JavaMethod method, ConditionEvents events) {
                    boolean called = method.getCallsOfSelf().stream()
                            .anyMatch(call -> call.getOriginOwner().getPackageName().contains(".shell")
                                    && !call.getOriginOwner().getPackageName().contains(".shell.ports"));
                    if (!called) {
                        events.add(SimpleConditionEvent.violated(
                                method, method.getFullName() + " has no active caller in ..shell.."));
                    }
                }
            });

    // 6. Type-Level Confidentiality: Secret<T> / Pii<T> guardrails
    @ArchTest
    static final ArchRule sensitiveCoreFieldsMustUseSecretOrPii = fields()
            .that()
            .areDeclaredInClassesThat()
            .resideInAPackage("..core..")
            .and()
            .doNotHaveModifier(com.tngtech.archunit.core.domain.JavaModifier.SYNTHETIC)
            .should(new ArchCondition<JavaField>("wrap sensitive fields in Secret<T> or Pii<T>") {
                @Override
                public void check(JavaField field, ConditionEvents events) {
                    if (field.getOwner().isEquivalentTo(Secret.class) || field.getOwner().isEquivalentTo(Pii.class)) {
                        return;
                    }
                    String lower = field.getName().toLowerCase(Locale.ROOT);
                    boolean looksSensitive = SENSITIVE_FIELD_TOKENS.stream().anyMatch(lower::contains);
                    if (looksSensitive
                            && !field.getRawType().isEquivalentTo(Secret.class)
                            && !field.getRawType().isEquivalentTo(Pii.class)) {
                        events.add(SimpleConditionEvent.violated(
                                field,
                                field.getFullName()
                                        + " looks sensitive and must be wrapped in Secret<T> or Pii<T>"));
                    }
                }
            });

    // 7. Ubiquitous Language: public type names must not use terms listed under Avoid in GLOSSARY.md
    @ArchTest
    static void publicTypesAvoidBannedGlossarySynonyms(JavaClasses classes) throws IOException {
        Set<String> banned = loadBannedGlossaryTerms(Path.of("GLOSSARY.md"));
        if (banned.isEmpty()) {
            return;
        }
        ArchRule rule = com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes()
                .that()
                .arePublic()
                .should(new ArchCondition<>("not use banned GLOSSARY.md synonyms " + banned) {
                    @Override
                    public void check(JavaClass javaClass, ConditionEvents events) {
                        String simpleName = javaClass.getSimpleName();
                        for (String term : banned) {
                            if (simpleName.contains(term)) {
                                events.add(SimpleConditionEvent.violated(
                                        javaClass,
                                        simpleName + " uses banned GLOSSARY.md synonym '" + term + "'"));
                            }
                        }
                    }
                });
        rule.check(classes);
    }

    // 8. Outward Humble Shell Guard (Two-Way Ratchet):
    // Keep shells and Driving Adapters free of scattered mutable domain fields.
    @ArchTest
    static final ArchRule shellAndAdaptersAvoidMutableFields = fields()
            .that()
            .areDeclaredInClassesThat()
            .resideInAnyPackage("..shell..", "..cli..", "..web..", "..tui..")
            .and()
            .doNotHaveModifier(com.tngtech.archunit.core.domain.JavaModifier.SYNTHETIC)
            .should()
            .beFinal();

    @ArchTest
    static final ArchRule shellAndAdaptersAvoidMutableCollectionState = fields()
            .that()
            .areDeclaredInClassesThat()
            .resideInAnyPackage("..shell..", "..cli..", "..web..", "..tui..")
            .and()
            .doNotHaveModifier(com.tngtech.archunit.core.domain.JavaModifier.SYNTHETIC)
            .and()
            .doNotHaveModifier(com.tngtech.archunit.core.domain.JavaModifier.STATIC)
            .should()
            .notHaveRawType(java.util.Map.class)
            .andShould()
            .notHaveRawType(java.util.Set.class)
            .andShould()
            .notHaveRawType(java.util.List.class);

    private static Set<String> loadBannedGlossaryTerms(Path glossaryPath) throws IOException {
        if (!Files.isRegularFile(glossaryPath)) {
            return Set.of();
        }
        String content = Files.readString(glossaryPath, StandardCharsets.UTF_8);
        Set<String> banned = new HashSet<>();
        Matcher matcher = AVOID_LINE.matcher(content);
        while (matcher.find()) {
            for (String raw : matcher.group(1).split(",")) {
                String cleaned = raw.replace("`", "").trim();
                if (!cleaned.isEmpty() && !cleaned.startsWith("<")) {
                    banned.add(cleaned);
                }
            }
        }
        return banned;
    }
}
