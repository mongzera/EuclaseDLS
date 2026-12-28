package com.mongzera.euclasedls.graphics;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class HelpPageTest {
    @Test
    void bundledPagesAndLogoAreAvailable(@TempDir Path directory) throws IOException {
        assertNotNull(HelpPage.class.getResource("/EuclaseDLSLogo.png"));
        assertTrue(HelpPage.COMPONENTS.load(directory).contains("Splitter"));
        assertTrue(HelpPage.SHORTCUTS.load(directory).contains("Ctrl+Z"));
        assertTrue(HelpPage.render(HelpPage.ABOUT.load(directory)).contains("<h1>EuclaseDLS</h1>"));
    }

    @Test
    void editsAreReloadedAndRemovingOverrideRestoresDefault(@TempDir Path directory) throws IOException {
        String original = HelpPage.ABOUT.load(directory);
        Path file = directory.resolve("about.md");
        Files.writeString(file, "**Custom**");
        assertTrue(HelpPage.render(HelpPage.ABOUT.load(directory)).contains("<strong>Custom</strong>"));
        Files.writeString(file, "Updated");
        assertEquals("Updated", HelpPage.ABOUT.load(directory));
        Files.delete(file);
        assertEquals(original, HelpPage.ABOUT.load(directory));
    }
}
