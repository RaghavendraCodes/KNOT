package org.example.knotcore;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

public class Repository {
    private static final Path KNOT_DIR = Paths.get("knot");
    private static final Path OBJECTS_DIR = KNOT_DIR.resolve("objects");

    public static boolean isInitialized() {
        if (!Files.exists(KNOT_DIR)) {
            System.out.println("fatal: not a knot repository. DO \n knot init");
            return false;
        }
        return true;
    }

    public static Path getObjectPath(String hash) throws IOException {
        String folder = hash.substring(0, 2);
        String file = hash.substring(2);
        Path dir = OBJECTS_DIR.resolve(folder);
        Files.createDirectories(dir);
        return dir.resolve(file);
    }

}
