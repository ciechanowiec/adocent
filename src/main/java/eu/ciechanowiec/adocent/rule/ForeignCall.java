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

/*
 * One call into a rule the project repository wrote. A custom rule is compiled during the run and
 * loaded in a class loader of its own, and it is called the same way it is loaded: through
 * reflection, whose InvocationTargetException carries whatever the rule threw. That is what lets a
 * rule that fails end the run with the failure exit code and one diagnostic naming the file, instead
 * of the failure travelling out of the run as an exception adocent never states.
 */
record ForeignCall(Rule rule, Path source) {

    private static final Class<?>[] NOTHING = {};

    RuleDescriptor descriptor() {
        return (RuleDescriptor) this.returned("descriptor", NOTHING);
    }

    List<Finding> findings(Document document) {
        Object raised = this.returned("check", new Class<?>[] {Document.class}, document);
        return ((Collection<?>) raised).stream().map(Finding.class::cast).toList();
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

    static String causeOf(ReflectiveOperationException exception) {
        return Optional.ofNullable(exception.getCause())
            .orElse(exception)
            .toString();
    }
}
