package eu.ciechanowiec.adocent.rule;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.lang.reflect.Executable;
import java.lang.reflect.Field;
import java.lang.reflect.GenericArrayType;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.RecordComponent;
import java.lang.reflect.Type;
import java.lang.reflect.TypeVariable;
import java.lang.reflect.WildcardType;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/*
 * The custom rule API as a closed set of types. A custom rule is compiled against the API package
 * alone, so a public signature there that names a type of any other adocent package would name a
 * type no rule can import. A fact only built-in rules read therefore stays out of the API, and a new
 * public type is a deliberate change to the pinned set rather than one that slips in.
 */
class ApiBoundaryTest {

    private static final String API = "eu.ciechanowiec.adocent.api";

    private static final Set<String> PINNED = Set.of(
        "Anchor", "BibliographyEntry", "Block", "BlockKind", "Document", "DocumentBody", "DocumentElement",
        "DocumentReading", "DocumentSource", "Finding", "Footnote", "Language", "ListItem", "MarkupIndex",
        "Paragraph", "Placement", "Reference", "RenderDiagnostic", "Rule", "RuleDescriptor", "RuleId", "Section",
        "Sentence", "Severity", "SourceClass", "SourceLine", "SourceSpan", "TableCell", "Word"
    );

    @Test
    void exposesExactlyThePinnedTypes() {
        assertEquals(
            PINNED,
            new ReflectedApi().exposed().stream().map(Class::getSimpleName).collect(Collectors.toUnmodifiableSet())
        );
    }

    @Test
    void namesNoTypeOutsideTheApiAndTheStandardLibrary() {
        List<String> foreign = new ReflectedApi().exposed().stream()
            .flatMap(ApiBoundaryTest::signatures)
            .flatMap(ApiBoundaryTest::named)
            .filter(type -> !type.isPrimitive())
            .map(Class::getName)
            .filter(name -> !name.startsWith("java.") && !name.startsWith(API + '.'))
            .distinct()
            .sorted()
            .toList();
        assertEquals(List.of(), foreign);
    }

    private static Stream<Type> signatures(Class<?> type) {
        Stream<Type> components = Optional.ofNullable(type.getRecordComponents()).stream()
            .flatMap(Arrays::stream).map(RecordComponent::getGenericType);
        Stream<Type> methods = Arrays.stream(type.getDeclaredMethods())
            .filter(method -> Modifier.isPublic(method.getModifiers()))
            .flatMap(method -> Stream.concat(Stream.of(method.getGenericReturnType()), executable(method)));
        Stream<Type> constructors = Arrays.stream(type.getDeclaredConstructors())
            .filter(constructor -> Modifier.isPublic(constructor.getModifiers()))
            .flatMap(ApiBoundaryTest::executable);
        Stream<Type> fields = Arrays.stream(type.getDeclaredFields())
            .filter(field -> Modifier.isPublic(field.getModifiers())).map(Field::getGenericType);
        Stream<Type> supertypes = Stream.concat(
            Arrays.stream(type.getGenericInterfaces()),
            Optional.ofNullable(type.getPermittedSubclasses()).stream().flatMap(Arrays::stream)
        );
        return Stream.of(components, methods, constructors, fields, supertypes).flatMap(stream -> stream);
    }

    private static Stream<Type> executable(Executable executable) {
        return Stream.concat(
            Arrays.stream(executable.getGenericParameterTypes()), Arrays.stream(executable.getGenericExceptionTypes())
        );
    }

    private static Stream<Class<?>> named(Type type) {
        if (type instanceof Class<?> plain) {
            return plain.isArray() ? named(plain.getComponentType()) : Stream.of(plain);
        }
        return parts(type).flatMap(ApiBoundaryTest::named);
    }

    private static Stream<Type> parts(Type type) {
        return Stream.of(parameterized(type), wildcard(type), array(type), variable(type)).flatMap(part -> part);
    }

    private static Stream<Type> parameterized(Type type) {
        return type instanceof ParameterizedType parameterized
            ? Stream.concat(
                Stream.of(parameterized.getRawType()), Arrays.stream(parameterized.getActualTypeArguments())
            )
            : Stream.of();
    }

    private static Stream<Type> wildcard(Type type) {
        return type instanceof WildcardType wildcard
            ? Stream.concat(Arrays.stream(wildcard.getUpperBounds()), Arrays.stream(wildcard.getLowerBounds()))
            : Stream.of();
    }

    private static Stream<Type> array(Type type) {
        return type instanceof GenericArrayType array ? Stream.of(array.getGenericComponentType()) : Stream.of();
    }

    /*
     * The bound of a type variable is read only as far as a plain class, because a bound that names
     * the variable itself would otherwise be walked forever.
     */
    private static Stream<Type> variable(Type type) {
        return type instanceof TypeVariable<?> variable
            ? Arrays.stream(variable.getBounds()).filter(Class.class::isInstance) : Stream.of();
    }
}
