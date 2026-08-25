package eu.ciechanowiec.adocent.rule;

import eu.ciechanowiec.adocent.api.Rule;
import eu.ciechanowiec.adocent.api.RuleDescriptor;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.SafePath;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Modifier;
import java.nio.file.Path;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * The custom rules of one project repository, compiled and loaded for one run.
 *
 * <p>Every file under the rules directory is compiled and loaded before any rule is selected to run,
 * which is why a rule the configuration file turns off still stops the run when it fails to compile
 * or to load. Loading a rule means more than defining its class: the class has to be shaped the way
 * the specification fixes, it has to construct, and it has to describe itself, and a rule that fails
 * any of those fails here rather than in the middle of checking a document.
 *
 * @param repository the project repository the rules belong to
 */
public record CustomRules(ProjectRepository repository) {

    private static final String GROUP = "Project";

    private static final String SUFFIX = ".java";

    /**
     * Compiles, loads and describes every custom rule of the repository.
     *
     * @return the loaded rules, in the order the files were compiled
     * @throws FailedRunException when a rule fails to compile, to load, to construct or to describe
     *                            itself, or when two rules declare one rule ID
     */
    public LoadedRules loaded() {
        List<SafePath> sources = new RuleSources(this.repository()).files();
        ClassLoader loader = new RuleCompilation(this.repository(), sources).loaded();
        List<CustomRule> loaded = sources.stream()
            .map(source -> this.instantiated(loader, source))
            .toList();
        refuseShared(loaded);
        return new LoadedRules(loaded);
    }

    private CustomRule instantiated(ClassLoader loader, SafePath source) {
        Path relative = this.repository().root().relativize(source.value());
        Class<?> loaded = declared(loader, relative);
        refuseShape(loaded, relative);
        Rule rule = constructed(loaded, relative);
        RuleDescriptor descriptor = new ForeignCall(rule, relative).descriptor();
        refuseIdentity(descriptor, relative);
        return new CustomRule(descriptor, rule, relative);
    }

    private static Class<?> declared(ClassLoader loader, Path relative) {
        String fileName = relative.getFileName().toString();
        String className = fileName.substring(0, fileName.length() - SUFFIX.length());
        try {
            return Class.forName(className, true, loader);
        } catch (ClassNotFoundException exception) {
            throw refusal(
                relative, "declares no class named %s".formatted(className), exception
            );
        }
    }

    private static void refuseShape(Class<?> loaded, Path relative) {
        if (!Rule.class.isAssignableFrom(loaded)) {
            throw new FailedRunException(
                "The custom rule %s declares a class that does not implement %s".formatted(
                    relative, Rule.class.getName()
                )
            );
        }
        int declared = loaded.getModifiers();
        if (!Modifier.isPublic(declared) || !Modifier.isFinal(declared)) {
            throw new FailedRunException(
                "The custom rule %s declares a class that is not public and final".formatted(relative)
            );
        }
    }

    private static Rule constructed(Class<?> loaded, Path relative) {
        try {
            return (Rule) constructor(loaded, relative).newInstance();
        } catch (InstantiationException | IllegalAccessException | InvocationTargetException exception) {
            throw refusal(relative, "could not be constructed", exception);
        }
    }

    /*
     * The specification asks a custom rule for a public constructor taking no argument, so a class
     * that offers none is refused by name rather than through whatever a construction attempt says.
     */
    private static Constructor<?> constructor(Class<?> loaded, Path relative) {
        try {
            return loaded.getConstructor();
        } catch (NoSuchMethodException exception) {
            throw refusal(relative, "declares no public constructor taking no argument", exception);
        }
    }

    private static void refuseIdentity(RuleDescriptor descriptor, Path relative) {
        RuleId identifier = descriptor.id();
        boolean named = GROUP.equals(identifier.group())
            && RuleId.written(identifier.toString()).filter(identifier::equals).isPresent();
        if (!named) {
            throw new FailedRunException(
                ("The custom rule %s declares the rule ID %s, and a custom rule ID takes the form "
                    + "Project.<PascalCaseName>").formatted(relative, identifier)
            );
        }
    }

    private static void refuseShared(Collection<CustomRule> loaded) {
        List<RuleId> identifiers = loaded.stream().map(rule -> rule.descriptor().id()).toList();
        identifiers.stream()
            .filter(identifier -> Collections.frequency(identifiers, identifier) > 1)
            .findFirst()
            .ifPresent(CustomRules::refuseSharing);
    }

    private static void refuseSharing(RuleId identifier) {
        throw new FailedRunException(
            "Two custom rules declare the rule ID %s".formatted(identifier)
        );
    }

    private static FailedRunException refusal(
        Path relative, String fault, ReflectiveOperationException exception
    ) {
        return new FailedRunException(
            "The custom rule %s %s: %s".formatted(relative, fault, ForeignCall.causeOf(exception))
        );
    }
}
