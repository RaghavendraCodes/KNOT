package org.example.commands;

import java.io.IOException;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.*;

import static org.example.utils.Compress.compress;

public class CommitCommand implements Command {

    @Override
    public void execute(String[] args) {
        Path knotDir = Paths.get("knot");
        Path indexPath = knotDir.resolve("index");
        Path objectsDir = knotDir.resolve("objects");
        Path headPath = knotDir.resolve("HEAD");
        Path mainRef = knotDir.resolve("refs/heads/main");

        if (!Files.exists(indexPath)) {
            System.out.println("No changes added to commit (index is empty).");
            return;
        }

        String message = String.join(" ", Arrays.copyOfRange(args, 0, args.length));
        if (message.isEmpty()) message = "No message";

        // 1️⃣ Read index entries (blob → file)
        Map<String, String> blobMap = new HashMap<>();
        try {
            for (String line : Files.readAllLines(indexPath)) {
                if (line.trim().isEmpty()) continue;
                String[] parts = line.split(" ", 2);
                blobMap.put(parts[1].trim(), parts[0].trim());
            }
        } catch (IOException e) {
            System.out.println("ERROR reading index: " + e.getMessage());
            return;
        }

        // 2️⃣ Build trees recursively
        String rootTreeHash;
        try {
            rootTreeHash = createTree(Paths.get("."), blobMap, objectsDir);
            System.out.println("Root tree: " + rootTreeHash);
        } catch (Exception e) {
            System.out.println("ERROR creating tree: " + e.getMessage());
            return;
        }

        // 3️⃣ Detect parent commit (if exists)
        String parentCommitHash = null;
        try {
            if (Files.exists(mainRef)) {
                parentCommitHash = Files.readString(mainRef).trim();
                if (!parentCommitHash.isEmpty()) {
                    System.out.println("Detected parent commit: " + parentCommitHash);
                }
            }
        } catch (IOException e) {
            System.out.println("ERROR reading parent ref: " + e.getMessage());
        }

        // 4️⃣ Create commit object content
        String commitContent = buildCommitContent(rootTreeHash, parentCommitHash, message);

        byte[] commitContentBytes = commitContent.getBytes();
        byte[] compressedCommitContent = compress(commitContentBytes);

        // 5️⃣ Hash the commit and store it
        try {
            String commitHash = sha1Hex(commitContentBytes);
            Path commitDir = objectsDir.resolve(commitHash.substring(0, 2));
            Files.createDirectories(commitDir);
            Path commitFile = commitDir.resolve(commitHash.substring(2));
            Files.write(commitFile, compressedCommitContent);
            System.out.println("Commit created: " + commitHash);

            // 6️⃣ Update refs and HEAD
            Files.createDirectories(mainRef.getParent());
            Files.writeString(mainRef, commitHash);
            Files.writeString(headPath, "ref: refs/heads/main");
            System.out.println("Updated HEAD -> main");

        } catch (Exception e) {
            System.out.println("ERROR writing commit: " + e.getMessage());
        }
    }

    // ------------------------------
    // Build commit content
    // ------------------------------
    private String buildCommitContent(String treeHash, String parentHash, String message) {
        String author = System.getProperty("user.name", "anonymous");
        String timestamp = Instant.now().getEpochSecond() + " +0530";

        // If parent exists, include it
        String parentLine = (parentHash != null && !parentHash.isEmpty())
                ? "parent " + parentHash + "\n"
                : "";

        return String.format(
                "tree %s%n" +
                        "%s" +  // parent line (if any)
                        "author %s %s%n" +
                        "committer %s %s%n%n" +
                        "%s%n",
                treeHash, parentLine, author, timestamp, author, timestamp, message
        );
    }

    // ------------------------------
    // Recursive tree creation
    // ------------------------------
    private static String createTree(Path folderPath, Map<String, String> blobHashes, Path objectsDir) throws Exception {
        List<String> entries = new ArrayList<>();

        try (DirectoryStream<Path> stream = Files.newDirectoryStream(folderPath)) {
            for (Path path : stream) {
                if (path.getFileName().toString().equals("knot")) continue;

                if (Files.isDirectory(path)) {
                    String subtreeHash = createTree(path, blobHashes, objectsDir);
                    entries.add("040000 tree " + subtreeHash + " " + path.getFileName());
                } else if (Files.isRegularFile(path)) {
                    String blobHash = blobHashes.get(path.toString());
                    if (blobHash != null) {
                        entries.add("100644 blob " + blobHash + " " + path.getFileName());
                    }
                }
            }
        }

        String treeContent = String.join("\n", entries);
        String treeHash = sha1Hex(treeContent.getBytes());

        Path treeDir = objectsDir.resolve(treeHash.substring(0, 2));
        Files.createDirectories(treeDir);
        Path treeFile = treeDir.resolve(treeHash.substring(2));

        if (!Files.exists(treeFile)) {
            Files.write(treeFile, treeContent.getBytes());
            System.out.println("Tree created: " + treeHash + " for folder " + folderPath);
        }

        return treeHash;
    }

    private static String sha1Hex(byte[] input) throws Exception {
        MessageDigest sha1 = MessageDigest.getInstance("SHA-1");
        StringBuilder sb = new StringBuilder();
        for (byte b : sha1.digest(input)) sb.append(String.format("%02x", b));
        return sb.toString();
    }
}
