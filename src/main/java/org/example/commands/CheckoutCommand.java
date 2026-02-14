package org.example.commands;

import org.example.utils.Decompress;

import java.io.IOException;
import java.nio.file.*;
import java.util.List;

/**
 * PURPOSE:
 * Restore (checkout) files from a given commit into the working directory.
 *
 * COMMAND:
 *   knot checkout <commit-hash>
 *
 * ALGORITHM:
 *  1. Find and decompress the commit object.
 *  2. Read its tree hash (snapshot of files).
 *  3. Recursively restore that tree and all blobs to the working directory.
 *  4. Overwrite current files with restored ones.
 *  5. (Optional) Update HEAD pointer to this commit.
 */
public class CheckoutCommand implements Command {

    @Override
    public void execute(String[] args) {
        if (args.length == 0) {
            System.out.println("Usage: knot checkout <commit-hash>");
            return;
        }

        String commitHash = args[0];
        Path knotDir = Paths.get("knot");
        Path objectsDir = knotDir.resolve("objects");
        Path commitFile = objectsDir
                .resolve(commitHash.substring(0, 2))
                .resolve(commitHash.substring(2));

        if (!Files.exists(commitFile)) {
            System.out.println("❌ Commit not found: " + commitHash);
            return;
        }

        try {
            // 1️⃣ Read and decompress commit content
            byte[] compressed = Files.readAllBytes(commitFile);
            byte[] decompressed = Decompress.decompress(compressed);
            String commitText = new String(decompressed);

            // 2️⃣ Extract tree hash
            String treeHash = extractTreeHash(commitText);
            if (treeHash == null) {
                System.out.println("❌ Tree not found in commit: " + commitHash);
                return;
            }

            System.out.println("🌳 Restoring tree " + treeHash + " from commit " + commitHash);

            // 3️⃣ Clear current directory (except . and knot folder)
            clearWorkingDirectory();

            // 4️⃣ Restore files from tree
            restoreTree(treeHash, Paths.get("."), objectsDir);

            // 5️⃣ Optionally update HEAD
            Path headRef = knotDir.resolve("refs/heads/main");
            Files.writeString(headRef, commitHash);

            System.out.println("✅ Checked out commit " + commitHash);

        } catch (Exception e) {
            System.out.println("ERROR during checkout: " + e.getMessage());
            e.printStackTrace();
        }
    }

    // -------------------------------
    // Extract "tree <hash>" line
    // -------------------------------
    private String extractTreeHash(String commitText) {
        List<String> lines = commitText.lines().toList();
        for (String line : lines) {
            if (line.startsWith("tree ")) {
                return line.split(" ")[1].trim();
            }
        }
        return null;
    }

    // -------------------------------
    // Clear current working directory (except knot folder)
    // -------------------------------
    private void clearWorkingDirectory() throws IOException {
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(Paths.get("."))) {
            for (Path path : stream) {
                if (path.getFileName().toString().equals("knot")) continue;
                if (Files.isDirectory(path)) {
                    deleteRecursively(path);
                } else {
                    Files.delete(path);
                }
            }
        }
    }

    private void deleteRecursively(Path dir) throws IOException {
        if (!Files.exists(dir)) return;
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir)) {
            for (Path path : stream) {
                if (Files.isDirectory(path)) deleteRecursively(path);
                else Files.delete(path);
            }
        }
        Files.delete(dir);
    }

    // -------------------------------
    // Restore tree recursively
    // -------------------------------
    private void restoreTree(String treeHash, Path destDir, Path objectsDir) throws IOException {
        Path treeFile = objectsDir
                .resolve(treeHash.substring(0, 2))
                .resolve(treeHash.substring(2));

        if (!Files.exists(treeFile)) {
            System.out.println("⚠️ Missing tree object: " + treeHash);
            return;
        }

        String treeContent = Files.readString(treeFile);
        for (String line : treeContent.split("\n")) {
            if (line.isBlank()) continue;
            String[] parts = line.split(" ");
            if (parts.length < 4) continue;

            String type = parts[1];
            String hash = parts[2];
            String name = parts[3];
            Path outputPath = destDir.resolve(name);

            if (type.equals("blob")) {
                Path blobFile = objectsDir
                        .resolve(hash.substring(0, 2))
                        .resolve(hash.substring(2));

                if (!Files.exists(blobFile)) {
                    System.out.println("⚠️ Missing blob: " + hash + " (" + name + ")");
                    continue;
                }

                byte[] blobCompressed = Files.readAllBytes(blobFile);
                byte[] blobDecompressed = Decompress.decompress(blobCompressed);
                Files.createDirectories(outputPath.getParent());
                Files.write(outputPath, blobDecompressed,
                        StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);

                System.out.println("📄 Restored: " + outputPath);

            } else if (type.equals("tree")) {
                Files.createDirectories(outputPath);
                restoreTree(hash, outputPath, objectsDir);
            }
        }
    }
}
