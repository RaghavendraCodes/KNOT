package org.example.commands;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.*;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import java.util.zip.Inflater;
import java.util.stream.Collectors;

public class StatusCommand implements Command {

    @Override
    public void execute(String[] args) {
        try {
            Path repoRoot = Paths.get(".").toAbsolutePath().normalize();
            Path knotDir = repoRoot.resolve("knot");
            Path indexPath = knotDir.resolve("index");

            // 1) Load index: map relativePath -> hash
            Map<String, String> indexMap = loadIndex(indexPath);
            if (indexMap.isEmpty()) {
                System.out.println("No commits or tracked files yet. Use `knot add <file>` to start tracking.");
                return;
            }

            // 2) Load HEAD commit tree (if present): map relativePath -> hash
            Map<String, String> headMap = loadHeadTree(knotDir).orElse(Collections.emptyMap());

            // 3) Walk working directory and compute current hashes
            Map<String, String> workingMap = new HashMap<>();
            Files.walk(repoRoot)
                    .filter(p -> Files.isRegularFile(p))
                    .filter(p -> !p.startsWith(knotDir))
                    .forEach(p -> {
                        String rel = repoRoot.relativize(p).toString().replace("\\", "/");
                        try {
                            byte[] content = Files.readAllBytes(p);
                            workingMap.put(rel, sha1Hex(content));
                        } catch (IOException e) {
                            // ignore unreadable files for now
                        }
                    });

            // 4) Produce reports
            List<String> stagedAddedOrModified = new ArrayList<>();   // index != HEAD
            List<String> stagedRemoved = new ArrayList<>();           // in HEAD but removed from index
            List<String> modifiedNotStaged = new ArrayList<>();       // working != index
            List<String> untracked = new ArrayList<>();               // working file not in index
            List<String> deleted = new ArrayList<>();                 // in index but missing in working dir

            // Files referenced by index
            for (Map.Entry<String, String> idxEntry : indexMap.entrySet()) {
                String path = idxEntry.getKey();
                String idxHash = idxEntry.getValue();
                String headHash = headMap.get(path);

                // staged (index vs head)
                if (headHash == null) {
                    // new file staged
                    stagedAddedOrModified.add(path + " (new file)");
                } else if (!headHash.equals(idxHash)) {
                    stagedAddedOrModified.add(path + " (modified)");
                }

                // check if file exists in working dir
                if (!workingMap.containsKey(path)) {
                    deleted.add(path);
                } else {
                    String workingHash = workingMap.get(path);
                    // modified but not staged: working != index
                    if (!idxHash.equals(workingHash)) {
                        // If working differs from index, it's modified (unstaged)
                        modifiedNotStaged.add(path);
                    }
                }
            }

            // Untracked: files in workingDir not present in index
            for (String w : workingMap.keySet()) {
                if (!indexMap.containsKey(w)) {
                    untracked.add(w);
                }
            }

            // Also capture files that were in HEAD but removed from index (rare) as staged removals
            for (String headPath : headMap.keySet()) {
                if (!indexMap.containsKey(headPath)) {
                    // If HEAD had it but index doesn't, and working doesn't have it either, that's a staged deletion
                    if (!workingMap.containsKey(headPath)) {
                        stagedRemoved.add(headPath);
                    }
                }
            }

            // Print nicely (like git)
            System.out.println("\nOn branch: " + getCurrentBranchOrHash(knotDir));
            System.out.println();

            final String RESET = "\u001B[0m";
            final String GREEN = "\u001B[32m";
            final String RED = "\u001B[31m";
            final String YELLOW = "\u001B[33m";
            final String CYAN = "\u001B[36m";

            if (!stagedAddedOrModified.isEmpty() || !stagedRemoved.isEmpty()) {
                System.out.println(CYAN + "Changes to be committed:" + RESET);
                stagedAddedOrModified.forEach(p -> System.out.println("  " + GREEN + "(staged)   " + p + RESET));
                stagedRemoved.forEach(p -> System.out.println("  " + GREEN + "(staged rm) " + p + RESET));
                System.out.println();
            }

            if (!modifiedNotStaged.isEmpty()) {
                System.out.println(CYAN + "Changes not staged for commit:" + RESET);
                modifiedNotStaged.forEach(p -> System.out.println("  " + RED + "(unstaged) " + p + RESET));
                System.out.println();
            }

            if (!untracked.isEmpty()) {
                System.out.println(CYAN + "Untracked files:" + RESET);
                untracked.forEach(p -> System.out.println("  " + YELLOW + "(untracked) " + p + RESET));
                System.out.println();
            }

            if (stagedAddedOrModified.isEmpty() && stagedRemoved.isEmpty()
                    && modifiedNotStaged.isEmpty() && untracked.isEmpty() && deleted.isEmpty()) {
                System.out.println(GREEN + "nothing to commit, working tree clean" + RESET);
            }

        } catch (Exception e) {
            System.out.println("ERROR: " + e.getMessage());
        }
    }

    // -------------------------
    // Helpers
    // -------------------------

    private Map<String, String> loadIndex(Path indexPath) {
        Map<String, String> indexMap = new HashMap<>();
        if (!Files.exists(indexPath)) return indexMap;
        try {
            List<String> lines = Files.readAllLines(indexPath);
            for (String line : lines) {
                line = line.trim();
                if (line.isEmpty()) continue;
                // split into two parts: hash and path (path may contain spaces)
                int firstSpace = line.indexOf(' ');
                if (firstSpace <= 0) continue;
                String hash = line.substring(0, firstSpace).trim();
                String path = line.substring(firstSpace + 1).trim().replace("\\", "/");
                // normalize leading "./" or ".\"
                if (path.startsWith("./")) path = path.substring(2);
                if (path.startsWith(".\\")) path = path.substring(2);
                indexMap.put(path, hash);
            }
        } catch (IOException e) {
            // ignore, return what we have
        }
        return indexMap;
    }

    private Optional<Map<String, String>> loadHeadTree(Path knotDir) {
        try {
            Path head = knotDir.resolve("HEAD");
            if (!Files.exists(head)) return Optional.empty();

            String headContent = new String(Files.readAllBytes(head)).trim();
            String commitHash = null;

            if (headContent.startsWith("ref:")) {
                // HEAD points to a ref, e.g., "ref: refs/heads/main"
                String ref = headContent.substring(4).trim();
                Path refPath = knotDir.resolve(ref);
                if (Files.exists(refPath)) {
                    commitHash = new String(Files.readAllBytes(refPath)).trim();
                } else {
                    return Optional.empty();
                }
            } else if (!headContent.isEmpty()) {
                commitHash = headContent;
            }

            if (commitHash == null || commitHash.isEmpty()) return Optional.empty();

            // Read commit object from objects/<first2>/<rest>
            Path commitObj = knotDir.resolve("objects").resolve(commitHash.substring(0, 2)).resolve(commitHash.substring(2));
            if (!Files.exists(commitObj)) return Optional.empty();

            byte[] commitBytes = readObjectBytes(commitObj);
            String commitText = new String(commitBytes);

            // find "tree <hash>" line
            String treeHash = null;
            for (String line : commitText.split("\\R")) {
                line = line.trim();
                if (line.startsWith("tree ")) {
                    treeHash = line.substring(5).trim();
                    break;
                }
            }
            if (treeHash == null) return Optional.empty();

            // now recursively read tree objects and produce map path -> blobHash
            Map<String, String> result = new HashMap<>();
            buildTreeMap(knotDir, treeHash, "", result);
            return Optional.of(result);

        } catch (Exception e) {
            return Optional.empty();
        }
    }

    // recursively parse tree objects (stored in knot/objects)
    // tree content is lines like:
    // "100644 blob <hash> filename"
    // "040000 tree <hash> dirname"
    private void buildTreeMap(Path knotDir, String treeHash, String prefix, Map<String, String> out) throws IOException {
        Path treeObj = knotDir.resolve("objects").resolve(treeHash.substring(0, 2)).resolve(treeHash.substring(2));
        if (!Files.exists(treeObj)) return;
        byte[] treeBytes = readObjectBytes(treeObj);
        String treeText = new String(treeBytes);
        for (String line : treeText.split("\\R")) {
            line = line.trim();
            if (line.isEmpty()) continue;
            String[] parts = line.split(" ");
            if (parts.length < 4) continue;
            String mode = parts[0];
            String type = parts[1];
            String hash = parts[2];
            // name might contain spaces, reconstruct
            String name = String.join(" ", Arrays.copyOfRange(parts, 3, parts.length));
            String path = prefix.isEmpty() ? name : prefix + "/" + name;
            if ("blob".equals(type)) {
                out.put(path.replace("\\", "/"), hash);
            } else if ("tree".equals(type)) {
                buildTreeMap(knotDir, hash, path, out);
            }
        }
    }

    // try to read object bytes; handle zlib/raw-deflate compressed or plaintext
    private byte[] readObjectBytes(Path objPath) throws IOException {
        byte[] raw = Files.readAllBytes(objPath);

        // Try decompress assuming raw-deflate (Inflater with nowrap=true)
        try {
            Inflater inflater = new Inflater(true);
            inflater.setInput(raw);
            ByteArrayOutputStream out = new ByteArrayOutputStream(raw.length * 2);
            byte[] buffer = new byte[4096];
            while (!inflater.finished()) {
                int count = inflater.inflate(buffer);
                if (count == 0) break;
                out.write(buffer, 0, count);
            }
            inflater.end();
            byte[] decompressed = out.toByteArray();
            if (decompressed.length > 0) return decompressed;
        } catch (Exception ignored) {
            // fall through to return raw
        }

        // If decompression failed or produced nothing, return raw bytes (object may be stored uncompressed)
        return raw;
    }

    private String sha1Hex(byte[] data) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            byte[] d = md.digest(data);
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException(e);
        }
    }

    private String getCurrentBranchOrHash(Path knotDir) {
        try {
            Path head = knotDir.resolve("HEAD");
            if (!Files.exists(head)) return "(no HEAD)";
            String headContent = new String(Files.readAllBytes(head)).trim();
            if (headContent.startsWith("ref:")) {
                String ref = headContent.substring(4).trim();
                return ref;
            } else if (!headContent.isEmpty()) {
                return headContent.substring(0, Math.min(10, headContent.length()));
            } else return "(no HEAD)";
        } catch (IOException e) {
            return "(unknown)";
        }
    }
}
