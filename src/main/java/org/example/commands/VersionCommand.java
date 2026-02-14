package org.example.commands;

import java.io.FileNotFoundException;
import java.io.FileReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public class VersionCommand implements Command {

    final String VERSION_PATH = "F:\\knot\\src\\main\\resources\\versions\\version.txt";

    @Override
    public void execute(String[] args) {
        try {
            String version = Files.readString(Path.of(VERSION_PATH), StandardCharsets.UTF_8).trim();
            System.out.println("knot version " + version);
        } catch (Exception e) {
            System.err.println("Failed to read version file: " + e.getMessage());
        }
    }
}
