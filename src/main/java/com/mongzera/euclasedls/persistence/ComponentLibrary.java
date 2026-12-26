package com.mongzera.euclasedls.persistence;

import com.mongzera.euclasedls.sim.circuit.CircuitDefinition;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** One palette entry per file. A bad file does not hide other components. */
public record ComponentLibrary(Map<Path, CircuitDefinition> entries, List<String> errors) {
    public static ComponentLibrary scan(Path directory) throws IOException {
        Files.createDirectories(directory);
        Map<Path, CircuitDefinition> entries = new LinkedHashMap<>();
        List<String> errors = new ArrayList<>();
        try (var files = Files.list(directory)) {
            for (Path file : files.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".json"))
                    .sorted().toList()) {
                try {
                    entries.put(file.toAbsolutePath().normalize(), CircuitJson.load(file));
                } catch (IOException error) {
                    errors.add(file.getFileName() + " - " + error.getMessage());
                }
            }
        }
        return new ComponentLibrary(entries, errors);
    }
}
