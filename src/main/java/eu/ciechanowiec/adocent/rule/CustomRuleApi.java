package eu.ciechanowiec.adocent.rule;

import eu.ciechanowiec.adocent.api.Rule;
import eu.ciechanowiec.adocent.host.CarriedResource;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The custom rule API written out as Java declarations, followed by one complete example.
 *
 * <p>The declarations are read off the loaded classes rather than kept as text, so what a run writes
 * is the API of the adocent JAR that is running rather than a description of some version of it. A
 * rule author therefore reads the exact signatures the compilation of their rule will be held to.
 */
public record CustomRuleApi() {

    private static final String EXAMPLE = "/rule/custom-rule-example.txt";

    private static final Set<String> INHERITED = Set.of("equals", "hashCode", "values", "valueOf");

    private static final List<String> SHORTENED = List.of(
        "eu.ciechanowiec.adocent.api.", "java.lang.", "java.util."
    );

    private static final String INDENT = "    ";

    /**
     * Writes the whole of the API, and one rule written against it.
     *
     * @return the declarations of every exposed type, followed by a complete example
     */
    public String text() {
        return Stream.concat(
            Stream.concat(
                Stream.of(
                    "The adocent custom rule API, package %s.".formatted(Rule.class.getPackageName())
                ),
                new ApiSurface().types().stream().map(CustomRuleApi::declared)
            ),
            Stream.of(new CarriedResource(EXAMPLE).text().strip())
        ).collect(Collectors.joining("\n\n"));
    }

    private static String declared(Class<?> type) {
        return Stream.concat(constants(type), methods(type))
            .collect(Collectors.joining("\n", "%s {%n".formatted(header(type)), "\n}"));
    }

    private static String header(Class<?> type) {
        if (type.isEnum()) {
            return "public enum %s".formatted(type.getSimpleName());
        }
        return type.isRecord()
            ? "public record %s(%s)".formatted(type.getSimpleName(), components(type))
            : "public%s interface %s".formatted(sealed(type), type.getSimpleName());
    }

    private static String sealed(Class<?> type) {
        return type.isSealed() ? " sealed" : "";
    }

    private static String components(Class<?> type) {
        return Arrays.stream(type.getRecordComponents())
            .map(component -> named(component.getGenericType().getTypeName(), component.getName()))
            .collect(Collectors.joining(", "));
    }

    private static Stream<String> constants(Class<?> type) {
        return Optional.ofNullable(type.getEnumConstants()).stream()
            .flatMap(Arrays::stream)
            .map(constant -> "%s%s;".formatted(INDENT, constant));
    }

    /*
     * A record states its components in the header already, and every reader knows what equals and
     * hashCode do, so neither is written out a second time as a method.
     */
    private static Stream<String> methods(Class<?> type) {
        Set<String> hidden = Stream.concat(
            INHERITED.stream(),
            Optional.ofNullable(type.getRecordComponents()).stream()
                .flatMap(Arrays::stream)
                .map(RecordComponent::getName)
        ).collect(Collectors.toUnmodifiableSet());
        return Arrays.stream(type.getDeclaredMethods())
            .filter(method -> Modifier.isPublic(method.getModifiers()))
            .filter(method -> !method.isSynthetic() && !hidden.contains(method.getName()))
            .sorted(Comparator.comparing(Method::getName))
            .map(CustomRuleApi::signature);
    }

    private static String signature(Method method) {
        return "%s%s%s %s(%s);".formatted(
            INDENT,
            Modifier.isStatic(method.getModifiers()) ? "static " : "",
            shortened(method.getGenericReturnType().getTypeName()),
            method.getName(),
            Arrays.stream(method.getParameters())
                .map(parameter -> named(parameter.getParameterizedType().getTypeName(), parameter.getName()))
                .collect(Collectors.joining(", "))
        );
    }

    private static String named(String type, String name) {
        return "%s %s".formatted(shortened(type), name);
    }

    private static String shortened(String type) {
        return SHORTENED.stream().reduce(type, (written, prefix) -> written.replace(prefix, ""));
    }
}
