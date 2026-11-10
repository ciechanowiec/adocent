package eu.ciechanowiec.adocent.conformance;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import lombok.experimental.UtilityClass;
import org.jspecify.annotations.Nullable;

/**
 * Every pattern the production classes hold, reached from their static fields however deep.
 *
 * <p>A pattern is reached through a static field holding it, through a collection, map, optional or
 * array holding it, and through any object of a production class, an enum constant and a record
 * among them, whose fields hold it. Each pattern is named by every top-level production class whose
 * static fields reach it, one of which is usually the class whose source file wrote it.
 */
@UtilityClass
final class HeldPatterns {

    private static final Path CLASSES = Path.of("target", "classes");

    private static final String CLASS_SUFFIX = ".class";

    private static final Set<String> DESCRIPTORS = Set.of("package-info.class", "module-info.class");

    private static final String NESTED = "$";

    private static final String PRODUCTION = "eu.ciechanowiec.adocent.";

    /**
     * Reads every production class and gives the patterns they hold.
     *
     * @return each pattern held, with the top-level classes that hold it
     */
    @SneakyThrows
    static Map<Pattern, Set<String>> all() {
        Map<Pattern, Set<String>> found = new LinkedHashMap<>();
        try (Stream<Path> files = Files.walk(CLASSES)) {
            files.map(HeldPatterns::named).flatMap(Optional::stream).toList()
                .forEach(type -> statics(type, new Holder(topLevel(type), found, identities())));
        }
        return Collections.unmodifiableMap(found);
    }

    private static Set<Object> identities() {
        return Collections.newSetFromMap(new IdentityHashMap<>());
    }

    private static Optional<Class<?>> named(Path file) {
        String relative = CLASSES.relativize(file).toString();
        boolean compiled = relative.endsWith(CLASS_SUFFIX);
        boolean descriptor = DESCRIPTORS.contains(file.getFileName().toString());
        return Optional.of(relative).filter(_ -> compiled && !descriptor)
            .map(name -> name.substring(0, name.length() - CLASS_SUFFIX.length()))
            .map(name -> loaded(name.replace(file.getFileSystem().getSeparator(), ".")));
    }

    @SneakyThrows
    private static Class<?> loaded(String binary) {
        return Class.forName(binary, false, HeldPatterns.class.getClassLoader());
    }

    private static void statics(Class<?> type, Holder holder) {
        Arrays.stream(type.getDeclaredFields()).filter(field -> Modifier.isStatic(field.getModifiers()))
            .forEach(field -> visit(read(field, type), holder));
    }

    private static String topLevel(Class<?> type) {
        String name = type.getName();
        return name.contains(NESTED) ? name.substring(0, name.indexOf(NESTED)) : name;
    }

    private static void visit(@Nullable Object value, Holder holder) {
        Optional.ofNullable(value).filter(holder.seen()::add).ifPresent(present -> walked(present, holder));
    }

    private static void walked(Object value, Holder holder) {
        switch (value) {
            case Pattern pattern -> holder.held(pattern);
            case Collection<?> elements -> elements.forEach(element -> visit(element, holder));
            case Map<?, ?> entries -> visit(List.of(entries.keySet(), entries.values()), holder);
            case Optional<?> optional -> optional.ifPresent(present -> visit(present, holder));
            case Object[] elements -> Arrays.stream(elements).forEach(element -> visit(element, holder));
            case null -> throw new IllegalArgumentException("A walk reaches only the values present");
            default -> fields(value, holder);
        }
    }

    private static void fields(Object value, Holder holder) {
        Stream.<Class<?>>iterate(value.getClass(), HeldPatterns::production, Class::getSuperclass)
            .flatMap(type -> Arrays.stream(type.getDeclaredFields()))
            .filter(field -> !Modifier.isStatic(field.getModifiers()))
            .forEach(field -> visit(read(field, value), holder));
    }

    private static boolean production(@Nullable Class<?> type) {
        return Optional.ofNullable(type).map(Class::getName).filter(name -> name.startsWith(PRODUCTION)).isPresent();
    }

    /*
     * The production classes and this test share one module, so a lookup with private access to the
     * declaring class reads any of its fields without changing what the field allows. A static field
     * ignores the object it is read from, so the class declaring it stands in for one.
     */
    @SneakyThrows
    private static @Nullable Object read(Field field, Object owner) {
        MethodHandle getter = MethodHandles.privateLookupIn(field.getDeclaringClass(), MethodHandles.lookup())
            .unreflectGetter(field);
        return Modifier.isStatic(field.getModifiers()) ? getter.invoke() : getter.invoke(owner);
    }

    /**
     * Where one walk from a static field records what it reaches.
     *
     * @param name  the top-level class whose static field the walk started from
     * @param found the patterns reached so far, with the classes that reached each
     * @param seen  the objects this class has already walked, compared by identity
     */
    private record Holder(String name, Map<Pattern, Set<String>> found, Set<Object> seen) {

        void held(Pattern pattern) {
            this.found().computeIfAbsent(pattern, _ -> new LinkedHashSet<>()).add(this.name());
        }
    }
}
