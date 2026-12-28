package io.github.leewyatt.rxcontrols;

import javafx.beans.property.ReadOnlyProperty;
import javafx.beans.value.WritableValue;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Tests that controls keep the members only their skins use out of the public
 * API: a read-only property has no public setter, and the scroll requests,
 * lifecycle hooks, transition flags and sync signals a skin works with are
 * reached through the access classes of the internal package.
 */
public class ControlSkinOnlyApiTest {

    private static final String ROOT_PACKAGE = "io.github.leewyatt.rxcontrols";
    private static final String PROPERTY_SUFFIX = "Property";

    @Test
    public void readOnlyPropertiesHaveNoPublicSetter() throws IOException, URISyntaxException {
        List<Class<?>> types = publicLibraryTypes();
        assertFalse(types.isEmpty(), "the scan must find the library classes");

        Set<String> offenders = new TreeSet<>();
        for (Class<?> type : types) {
            for (Method method : type.getMethods()) {
                if (!isLibraryReadOnlyProperty(method)) {
                    continue;
                }
                String name = method.getName();
                String base = name.substring(0, name.length() - PROPERTY_SUFFIX.length());
                String setter = "set" + Character.toUpperCase(base.charAt(0)) + base.substring(1);
                for (Method candidate : type.getMethods()) {
                    if (candidate.getName().equals(setter) && candidate.getParameterCount() == 1) {
                        offenders.add(candidate.getDeclaringClass().getSimpleName() + "." + setter);
                    }
                }
            }
        }
        assertEquals(Set.of(), offenders, "a read-only property must not have a public setter");
    }

    @Test
    public void skinOnlyMethodsAreNotPublic() {
        List<String> pendingScroll = List.of("hasPendingScroll", "getPendingScrollIndex",
                "getPendingScrollDelta", "getPendingScrollAlignment", "clearPendingScroll");
        List<String> sectionScroll = List.of("getPendingScrollSectionIndex");
        Map<Class<?>, List<String>> skinOnly = Map.of(
                RXListView.class, concat(pendingScroll, sectionScroll),
                RXTileView.class, concat(pendingScroll, sectionScroll),
                RXMasonryView.class, pendingScroll,
                RXDialog.class, List.of("hideCompleted"),
                RXSnackbarHost.class, List.of("notifyShown", "notifyDismissed"),
                RXCascaderView.class, List.of("columnsRevisionProperty", "getColumnsRevision",
                        "getScrollToSelectionRevision"),
                RXCarousel.class, List.of("isAnimateTransition", "getDirectionHint"),
                RXAudioSpectrum.class, List.of("updateSequenceProperty", "getMagnitudeCount",
                        "copyMagnitudesTo"));

        Set<String> offenders = new TreeSet<>();
        skinOnly.forEach((type, names) -> {
            for (Method method : type.getMethods()) {
                if (names.contains(method.getName())) {
                    offenders.add(type.getSimpleName() + "." + method.getName());
                }
            }
        });
        assertEquals(Set.of(), offenders, "members only a skin uses must not be public");
    }

    private static boolean isLibraryReadOnlyProperty(Method method) {
        Class<?> returnType = method.getReturnType();
        return method.getName().endsWith(PROPERTY_SUFFIX)
                && method.getParameterCount() == 0
                && method.getDeclaringClass().getName().startsWith(ROOT_PACKAGE)
                && ReadOnlyProperty.class.isAssignableFrom(returnType)
                && !WritableValue.class.isAssignableFrom(returnType);
    }

    private static List<String> concat(List<String> first, List<String> second) {
        return Stream.concat(first.stream(), second.stream()).collect(Collectors.toList());
    }

    // Every public class of the exported packages, read from the compiled classes
    // without initializing them.
    private static List<Class<?>> publicLibraryTypes() throws IOException, URISyntaxException {
        Path classesRoot = Paths.get(RXListView.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        Path packageRoot = classesRoot.resolve(ROOT_PACKAGE.replace('.', '/'));
        Path internalRoot = packageRoot.resolve("internal");
        ClassLoader loader = ControlSkinOnlyApiTest.class.getClassLoader();
        List<Class<?>> types = new ArrayList<>();
        try (Stream<Path> files = Files.walk(packageRoot)) {
            for (Path file : files.filter(f -> f.toString().endsWith(".class")).collect(Collectors.toList())) {
                if (file.startsWith(internalRoot)) {
                    continue;
                }
                String relative = classesRoot.relativize(file).toString();
                String className = relative.substring(0, relative.length() - ".class".length())
                        .replace(file.getFileSystem().getSeparator(), ".");
                Class<?> type;
                try {
                    type = Class.forName(className, false, loader);
                } catch (ClassNotFoundException e) {
                    throw new IllegalStateException(className, e);
                }
                if (isPublicApi(type)) {
                    types.add(type);
                }
            }
        }
        return types;
    }

    private static boolean isPublicApi(Class<?> type) {
        for (Class<?> current = type; current != null; current = current.getDeclaringClass()) {
            if (!Modifier.isPublic(current.getModifiers()) || current.isAnonymousClass()
                    || current.isLocalClass()) {
                return false;
            }
        }
        return true;
    }
}
