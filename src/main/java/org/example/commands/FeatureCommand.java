package org.example.commands;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public class FeatureCommand implements Command {

    final String FEATURES_PATH = "F:\\knot\\src\\main\\resources\\versions\\features.txt";

    @Override
    public void execute(String[] args) {
        try {
            List<String> features = Files.readAllLines(Path.of(FEATURES_PATH), StandardCharsets.UTF_8);
            System.out.println("Features in this version:");
            for (String feature : features) {
                System.out.println(feature);
            }
        } catch (Exception e) {
            System.err.println("Failed to read features file: " + e.getMessage());
        }

    }
}
