package eu.ciechanowiec.adocent.rule;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.RecordComponent;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.SneakyThrows;

/*
 * The custom rule API as the loaded classes state it. This is the oracle the written document is
 * held to: it settles which types the package exposes and which members each of them declares, and
 * it leaves to the document everything a class file cannot carry, which is parameter names, the
 * order of the members and the order of the types.
 */
record ReflectedApi() {

    private static final Path SOURCES = Path.of("src/main/java/eu/ciechanowiec/adocent/api");

    private static final String PACKAGE = "eu.ciechanowiec.adocent.api";

    private static final String SUFFIX = ".java";

    private static final Set<String> HIDDEN = Set.of(
        "equals", "hashCode", "toString", "values", "valueOf"
    );

    private static final List<String> SHORTENED = List.of(
        PACKAGE + '.', "java.lang.", "java.util.", "java.nio.file."
    );

    Map<String, Set<String>> types() {
        return this.exposed().stream().collect(
            Collectors.toUnmodifiableMap(ReflectedApi::header, ReflectedApi::members)
        );
    }

    @SneakyThrows
    List<Class<?>> exposed() {
        try (Stream<Path> listed = Files.list(SOURCES)) {
            List<String> names = listed.map(source -> source.getFileName().toString())
                .filter(name -> name.endsWith(SUFFIX))
                .map(name -> name.substring(0, name.length() - SUFFIX.length()))
                .filter(name -> !"package-info".equals(name))
                .toList();
            return names.stream().map(ReflectedApi::loaded).toList();
        }
    }

    @SneakyThrows
    private static Class<?> loaded(String name) {
        return Class.forName("%s.%s".formatted(PACKAGE, name));
    }

    private static String header(Class<?> type) {
        if (type.isEnum()) {
            return "public enum %s".formatted(type.getSimpleName());
        }
        return type.isRecord()
            ? "public record %s(%s)".formatted(type.getSimpleName(), components(type))
            : declared(type);
    }

    private static String declared(Class<?> type) {
        String sealed = type.isSealed() ? " sealed" : "";
        return "public%s interface %s".formatted(sealed, type.getSimpleName());
    }

    private static String components(Class<?> type) {
        return Arrays.stream(type.getRecordComponents())
            .map(component -> named(component.getGenericType().getTypeName(), component.getName()))
            .collect(Collectors.joining(", "));
    }

    private static Set<String> members(Class<?> type) {
        return Stream.of(constants(type), methods(type), constructors(type)).flatMap(members -> members)
            .collect(Collectors.toUnmodifiableSet());
    }

    private static Stream<String> constructors(Class<?> type) {
        Class<?>[] canonical = Optional.ofNullable(type.getRecordComponents()).stream().flatMap(Arrays::stream)
            .map(RecordComponent::getType).toArray(Class<?>[]::new);
        return Arrays.stream(type.getDeclaredConstructors())
            .filter(constructor -> Modifier.isPublic(constructor.getModifiers()))
            .filter(constructor -> !Arrays.equals(constructor.getParameterTypes(), canonical))
            .map(
                constructor -> "%s(%s)".formatted(
                    type.getSimpleName(),
                    Arrays.stream(constructor.getGenericParameterTypes())
                        .map(parameter -> shortened(parameter.getTypeName())).collect(Collectors.joining(", "))
                )
            );
    }

    private static Stream<String> constants(Class<?> type) {
        return Optional.ofNullable(type.getEnumConstants()).stream()
            .flatMap(Arrays::stream)
            .map(String::valueOf);
    }

    /*
     * A record states its components in the header already, and every reader knows what equals,
     * hashCode and toString do, so none of them is written out a second time as a method.
     */
    private static Stream<String> methods(Class<?> type) {
        Set<String> covered = Stream.concat(
            HIDDEN.stream(),
            Optional.ofNullable(type.getRecordComponents()).stream()
                .flatMap(Arrays::stream)
                .map(RecordComponent::getName)
        ).collect(Collectors.toUnmodifiableSet());
        return Arrays.stream(type.getDeclaredMethods())
            .filter(method -> Modifier.isPublic(method.getModifiers()))
            .filter(method -> !method.isSynthetic() && !covered.contains(method.getName()))
            .map(ReflectedApi::signature);
    }

    private static String signature(Method method) {
        return "%s%s %s(%s)".formatted(
            Modifier.isStatic(method.getModifiers()) ? "static " : "",
            shortened(method.getGenericReturnType().getTypeName()),
            method.getName(),
            Arrays.stream(method.getParameters())
                .map(parameter -> shortened(parameter.getParameterizedType().getTypeName()))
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
