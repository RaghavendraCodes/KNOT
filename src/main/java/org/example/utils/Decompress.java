package org.example.utils;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.*;
import java.util.List;
import java.util.stream.Stream;
import java.util.zip.Inflater;

public class Decompress {

    // Decompress given raw compressed bytes
    public static byte[] decompress(byte[] compressedData) {
        if (compressedData == null || compressedData.length == 0) {
            return new byte[0];
        }

        Inflater inflater = new Inflater(true);
        try (ByteArrayOutputStream outputStream = new ByteArrayOutputStream(compressedData.length)) {
            byte[] buffer = new byte[4096];
            inflater.setInput(compressedData);

            while (!inflater.finished()) {
                int count = inflater.inflate(buffer);
                outputStream.write(buffer, 0, count);
            }

            return outputStream.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("Decompression failed: " + e.getMessage(), e);
        } finally {
            inflater.end();
        }
    }

    // Search for object by full or partial SHA inside knot/objects
    public static Path findObject(String sha) {
        Path objectsDir = Paths.get("knot", "objects");
        if (!Files.exists(objectsDir)) {
            throw new RuntimeException("No 'knot/objects' directory found.");
        }

        // Try direct lookup first (Git-style)
        if (sha.length() >= 4) {
            Path expectedPath = objectsDir.resolve(sha.substring(0, 2)).resolve(sha.substring(2));
            if (Files.exists(expectedPath)) return expectedPath;
        }

        // Fallback: scan all objects for a match (partial hash allowed)
        try (Stream<Path> files = Files.walk(objectsDir)) {
            return files
                    .filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().startsWith(sha))
                    .findFirst()
                    .orElseThrow(() -> new RuntimeException("Object not found for SHA: " + sha));
        } catch (IOException e) {
            throw new RuntimeException("Error searching objects: " + e.getMessage(), e);
        }
    }

    // (Optional) Search index file for file name -> sha mapping
    public static String findShaFromIndex(String fileName) {
        Path indexPath = Paths.get("knot", "index");
        if (!Files.exists(indexPath)) return null;

        try {
            List<String> lines = Files.readAllLines(indexPath);
            for (String line : lines) {
                String[] parts = line.split(" ");
                if (parts.length == 2 && parts[1].equals(fileName)) {
                    return parts[0]; // return sha
                }
            }
        } catch (IOException e) {
            throw new RuntimeException("Error reading index: " + e.getMessage(), e);
        }

        return null;
    }

    // Main helper — find + decompress
    public static byte[] getDecompressedObject(String identifier) {
        String sha = identifier;

        // If input is a filename, check index first
        if (!identifier.matches("[0-9a-fA-F]+")) {
            String fromIndex = findShaFromIndex(identifier);
            if (fromIndex != null) sha = fromIndex;
            else throw new RuntimeException("File not found in index: " + identifier);
        }

        Path objectPath = findObject(sha);

        try {
            byte[] compressedData = Files.readAllBytes(objectPath);
            return decompress(compressedData);
        } catch (IOException e) {
            throw new RuntimeException("Error reading object file: " + e.getMessage(), e);
        }
    }
}
