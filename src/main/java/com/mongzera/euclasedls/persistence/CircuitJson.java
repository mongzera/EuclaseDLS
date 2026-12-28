package com.mongzera.euclasedls.persistence;

import com.google.gson.*;
import com.mongzera.euclasedls.sim.circuit.CircuitDefinition;
import com.mongzera.euclasedls.sim.circuit.CircuitDefinition.Connection;
import com.mongzera.euclasedls.sim.circuit.GateDefinition;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/** Version 1 embeds subcircuits so a file never depends on an external library. */
public final class CircuitJson {
    private static final Gson JSON = new GsonBuilder().setStrictness(Strictness.STRICT)
            .setPrettyPrinting().create();

    private CircuitJson() {}

    public static void save(Path file, CircuitDefinition definition) throws IOException {
        JsonObject root = new JsonObject();
        root.addProperty("version", 1);
        root.add("circuit", encode(definition));
        validate(root);
        Files.writeString(file, JSON.toJson(root));
    }

    public static CircuitDefinition load(Path file) throws IOException {
        try {
            return validate(JSON.fromJson(Files.readString(file), JsonObject.class));
        } catch (JsonParseException error) {
            throw new IOException("Malformed circuit JSON: " + error.getMessage(), error);
        }
    }

    private static CircuitDefinition validate(JsonObject root) throws IOException {
        try {
            if (root == null || number(root, "version") != 1) {
                throw new IllegalArgumentException("Expected circuit file version 1");
            }
            CircuitDefinition definition = decode(field(root, "circuit").getAsJsonObject());
            definition.instantiate();
            return definition;
        } catch (IllegalArgumentException | IllegalStateException error) {
            throw new IOException("Invalid circuit: " + error.getMessage(), error);
        }
    }

    public static JsonObject encode(CircuitDefinition definition) {
        JsonObject result = new JsonObject();
        result.addProperty("name", definition.name());
        result.add("inputs", JSON.toJsonTree(definition.inputs()));
        result.add("outputs", JSON.toJsonTree(definition.outputs()));
        if (definition.inputWidths().size() != definition.inputs().size())
            result.add("inputWidths", JSON.toJsonTree(definition.inputWidths()));
        if (definition.outputWidths().size() != definition.outputs().size())
            result.add("outputWidths", JSON.toJsonTree(definition.outputWidths()));
        JsonArray parts = new JsonArray();
        new TreeMap<>(definition.components()).forEach((id, gate) -> {
            JsonObject part = new JsonObject();
            part.addProperty("id", id);
            if (gate instanceof CircuitDefinition child) {
                part.addProperty("type", "CIRCUIT");
                part.add("definition", encode(child));
            } else if (gate instanceof GateDefinition.Delay delay) {
                part.addProperty("type", "DELAY");
                part.addProperty("delayMillis", delay.millis());
            } else {
                part.addProperty("type", ((GateDefinition.Basic) gate).name());
            }
            parts.add(part);
        });
        result.add("components", parts);
        result.add("connections", JSON.toJsonTree(definition.connections()));
        return result;
    }

    public static CircuitDefinition decode(JsonObject data) {
        String name = text(field(data, "name"));
        List<String> inputs = labels(data, "inputs");
        List<String> outputs = labels(data, "outputs");
        Map<String, GateDefinition> components = new HashMap<>();
        for (JsonElement item : field(data, "components").getAsJsonArray()) {
            JsonObject part = item.getAsJsonObject();
            String id = text(field(part, "id"));
            String type = text(field(part, "type"));
            GateDefinition gate = switch (type) {
                case "CIRCUIT" -> decode(field(part, "definition").getAsJsonObject());
                case "DELAY" -> new GateDefinition.Delay(number(part, "delayMillis"));
                default -> GateDefinition.Basic.valueOf(type);
            };
            if (components.put(id, gate) != null) throw new IllegalArgumentException("Duplicate ID " + id);
        }
        List<Connection> connections = new ArrayList<>();
        Set<Integer> driven = new HashSet<>();
        for (JsonElement item : field(data, "connections").getAsJsonArray()) {
            JsonObject wire = item.getAsJsonObject();
            Connection connection = new Connection(text(field(wire, "source")), number(wire, "output"),
                    text(field(wire, "target")), number(wire, "input"));
            connections.add(connection);
            if (connection.target().equals(CircuitDefinition.OUTPUT)) driven.add(connection.input());
        }
        if (outputs.isEmpty() || driven.size() != outputs.size()) {
            throw new IllegalArgumentException(name + " needs connected output terminals");
        }
        return new CircuitDefinition(name, inputs, outputs, components, connections,
                widths(data, "inputWidths", inputs.size()), widths(data, "outputWidths", outputs.size()));
    }

    private static List<Integer> widths(JsonObject data, String key, int count) {
        if (!data.has(key)) return Collections.nCopies(count, 1);
        List<Integer> widths = new ArrayList<>();
        for (JsonElement item : field(data, key).getAsJsonArray()) {
            if (!item.isJsonPrimitive() || !item.getAsJsonPrimitive().isNumber())
                throw new IllegalArgumentException("Invalid " + key);
            widths.add(Integer.parseInt(item.getAsString()));
        }
        return widths;
    }

    private static List<String> labels(JsonObject data, String key) {
        List<String> names = new ArrayList<>();
        for (JsonElement label : field(data, key).getAsJsonArray()) names.add(text(label));
        return names;
    }

    private static JsonElement field(JsonObject data, String key) {
        if (!data.has(key) || data.get(key).isJsonNull()) throw new IllegalArgumentException("Missing " + key);
        return data.get(key);
    }

    private static String text(JsonElement value) {
        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString() || value.getAsString().isBlank()) {
            throw new IllegalArgumentException("Expected a non-empty string");
        }
        return value.getAsString();
    }

    private static int number(JsonObject data, String key) {
        JsonElement value = field(data, key);
        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) {
            throw new IllegalArgumentException("Expected integer for " + key);
        }
        return Integer.parseInt(value.getAsString());
    }
}
