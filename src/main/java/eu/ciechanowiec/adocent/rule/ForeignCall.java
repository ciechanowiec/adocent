package eu.ciechanowiec.adocent.rule;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.Rule;
import eu.ciechanowiec.adocent.api.RuleDescriptor;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/*
 * One call into a rule the project repository wrote. A custom rule is compiled during the run and
 * loaded in a class loader of its own, and it is called the same way it is loaded: through
 * reflection, whose InvocationTargetException carries whatever the rule threw. That is what lets a
 * rule that fails end the run with the failure exit code and one diagnostic naming the file, instead
 * of the failure traveling out of the run as an exception adocent never states.
 *
 * What a rule answers with is read the same way. A rule is compiled against the published API, so the
 * compiler settles the declared types, but nothing stops a rule from answering with null or with a
 * collection holding something other than a finding. Reading the answer through a cast alone would
 * turn either of those into a NullPointerException or a ClassCastException naming nothing, so the
 * answer is checked and refused here, where the file that gave it is still known.
 */
record ForeignCall(Rule rule, Path source) {

    private static final Class<?>[] NOTHING = {};

    private static final String DESCRIPTOR = "descriptor";

    private static final String CHECK = "check";

    private static final String NOTHING_AT_ALL = "nothing";

    RuleDescriptor descriptor() {
        return this.typed(this.returned(DESCRIPTOR, NOTHING), RuleDescriptor.class, DESCRIPTOR);
    }

    List<Finding> findings(Document document) {
        Object raised = this.returned(CHECK, new Class<?>[] {Document.class}, document);
        if (raised instanceof Collection<?> answered) {
            return answered.stream()
                .map(element -> this.typed(element, Finding.class, CHECK))
                .toList();
        }
        throw this.untyped(raised, CHECK, Collection.class);
    }

    private Object returned(String method, Class<?>[] signature, Object... arguments) {
        try {
            Method declared = Rule.class.getMethod(method, signature);
            return declared.invoke(this.rule(), arguments);
        } catch (NoSuchMethodException | IllegalAccessException | InvocationTargetException exception) {
            throw new FailedRunException(
                "The custom rule %s failed in %s: %s".formatted(
                    this.source(), method, causeOf(exception)
                )
            );
        }
    }

    private <T> T typed(@Nullable Object answer, Class<T> owed, String method) {
        return Optional.ofNullable(answer)
            .filter(owed::isInstance)
            .map(owed::cast)
            .orElseThrow(() -> this.untyped(answer, method, owed));
    }

    private FailedRunException untyped(@Nullable Object answer, String method, Class<?> owed) {
        return new FailedRunException(
            "The custom rule %s answered %s with %s, and a %s was owed".formatted(
                this.source(), method, named(answer), owed.getSimpleName()
            )
        );
    }

    private static String named(@Nullable Object answer) {
        return Optional.ofNullable(answer)
            .map(given -> given.getClass().getName())
            .orElse(NOTHING_AT_ALL);
    }

    static String causeOf(ReflectiveOperationException exception) {
        return Optional.ofNullable(exception.getCause())
            .orElse(exception)
            .toString();
    }
}
