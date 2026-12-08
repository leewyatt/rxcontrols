package io.github.leewyatt.rxcontrols.theme;

import io.github.leewyatt.rxcontrols.RXDialogContentBase;
import io.github.leewyatt.rxcontrols.RXSkeletonPane;
import javafx.scene.Node;
import javafx.scene.control.Cell;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Every public node of the library brings the library style sheet, so the theme
 * reaches the application nodes placed in any control or layout of the library,
 * such as a JavaFX input control or a message label marked by the validation
 * feedback. Cells and dialog content are left out: they always sit inside the
 * view or dialog of the library that shows them.
 */
class RXUserAgentStylesheetTest {

    private static final String LIBRARY_PACKAGE = "io.github.leewyatt.rxcontrols";

    @Test
    void everyPublicNodeBringsTheLibraryStylesheet() throws Exception {
        Path classes = Path.of(RXSkeletonPane.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        List<String> missing = new ArrayList<>();
        int checked = 0;
        try (Stream<Path> files = Files.walk(classes)) {
            for (Path file : (Iterable<Path>) files::iterator) {
                Class<?> type = publicNode(classes, file);
                if (type == null || Cell.class.isAssignableFrom(type) || type == RXDialogContentBase.class) {
                    continue;
                }
                checked++;
                Class<?> owner = type.getMethod("getUserAgentStylesheet").getDeclaringClass();
                if (!owner.getName().startsWith(LIBRARY_PACKAGE)) {
                    missing.add(type.getSimpleName());
                }
            }
        }
        assertTrue(checked > 100, "found only " + checked + " public nodes in " + classes);
        assertEquals(List.of(), missing);
    }

    /** The public top-level node class compiled into the file, or null. */
    private static Class<?> publicNode(Path classes, Path file) throws ClassNotFoundException {
        String name = classes.relativize(file).toString().replace(file.getFileSystem().getSeparator(), "/");
        if (!name.endsWith(".class") || name.contains("$") || name.contains("/internal/")
                || name.equals("module-info.class")) {
            return null;
        }
        String className = name.substring(0, name.length() - ".class".length()).replace('/', '.');
        Class<?> type = Class.forName(className, false, RXSkeletonPane.class.getClassLoader());
        boolean publicNode = Node.class.isAssignableFrom(type) && Modifier.isPublic(type.getModifiers());
        return publicNode ? type : null;
    }
}
