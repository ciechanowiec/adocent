package eu.ciechanowiec.adocent.rule;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Optional;
import javax.tools.JavaFileManager;
import javax.tools.StandardLocation;
import lombok.SneakyThrows;
import org.jspecify.annotations.Nullable;

/**
 * The files a custom rule is compiled against, with every adocent package but the API hidden.
 *
 * <p>The adocent classes are all on the classpath of the compilation, because the API is read from
 * the same place as the rest of them. A package of adocent other than the API is listed as holding
 * nothing, so a rule that imports one is refused with the ordinary error for a package that does not
 * exist, located at the import that names it. Everything else the compilation asks for is read
 * through the given file manager unchanged.
 *
 * @param delegate the file manager everything the compilation reads is read through
 */
record ApiOnlyFiles(JavaFileManager delegate) implements InvocationHandler {

    private static final String OWN = "eu.ciechanowiec.adocent";

    private static final String API = OWN + ".api";

    private static final String LISTING = "list";

    /**
     * Gives the file manager the compilation reads through.
     *
     * @return a file manager that answers as the given one does, except for the hidden packages
     */
    JavaFileManager reading() {
        return (JavaFileManager) Proxy.newProxyInstance(
            ApiOnlyFiles.class.getClassLoader(), new Class<?>[] {JavaFileManager.class}, this
        );
    }

    /*
     * A call the delegate answers with an exception is answered with that same exception, so the
     * compilation sees what the file manager itself threw rather than the reflective wrapping of it.
     */
    @Override
    @SneakyThrows
    public @Nullable Object invoke(Object proxy, Method method, Object @Nullable [] arguments) {
        Object[] given = Optional.ofNullable(arguments).orElseGet(() -> new Object[0]);
        if (hidden(method, given)) {
            return List.of();
        }
        try {
            return method.invoke(this.delegate(), given);
        } catch (InvocationTargetException exception) {
            throw Optional.ofNullable(exception.getCause()).orElse(exception);
        }
    }

    private static boolean hidden(Method method, Object... arguments) {
        boolean listing = LISTING.equals(method.getName()) && arguments[0] == StandardLocation.CLASS_PATH;
        return listing && arguments[1] instanceof String name && hidden(name);
    }

    private static boolean hidden(String packageName) {
        boolean own = OWN.equals(packageName) || packageName.startsWith(OWN + '.');
        return own && !API.equals(packageName);
    }
}
