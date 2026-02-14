package org.example.commands;

import org.example.utils.Compress;

import java.io.IOException;
import java.nio.file.*;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import java.util.stream.Collectors;

import static org.example.utils.ByteToHex.bytesToHex;
import static org.example.utils.Compress.compress;
import static org.example.utils.FetchAllFiles.fetchAllFilesFromPath;

public class AddCommand implements Command {

    @Override
    public void execute(String[] args) {

        // checks if knot folder exists or not.
        Path knotDir = Paths.get("knot");
        if (!Files.exists(knotDir)) {
            System.out.println("fatal: not a knot repository. DO \n knot init");
            return;
        }

        // Load .knotignore file (if exists) and get patterns to ignore
        Set<String> ignorePatterns = loadKnotIgnore();

        // considering multiple files.
        final String[] fileNames = Arrays.copyOfRange(args, 0, args.length);

        // when given . instead of all files.
        // fetches all the files and returns a string of list
        // with all the file names in it.
        List<String> filesToAdd = fetchAllFilesFromPath(fileNames);

        // Filter out files that match the patterns in .knotignore
        filesToAdd = filesToAdd.stream()
                .filter(file -> !shouldIgnore(file, ignorePatterns))
                .collect(Collectors.toList());

        if (filesToAdd.isEmpty()) {
            System.out.println("No files to add after applying .knotignore rules.");
            return;
        }

        // Keep a map of file -> blobHash for later tree creation
        Map<String, String> blobHashes = new HashMap<>();

        // iterates over each file and creates a blob if not exists.
        for (String fileName : filesToAdd) {
            Path filePath = Paths.get(fileName);
            if (!Files.exists(filePath)) {
                System.out.println("Error: File " + fileName + " does not exist.");
                return;
            }

            byte[] content = new byte[0];
            byte[] compressedContent = new byte[0];

            // read file content.
            try {
                content = Files.readAllBytes(filePath);
                compressedContent = compress(content);
            } catch (IOException e) {
                System.out.println("ERROR : " + (e.getStackTrace()));
            }

            // compute sha-1 hash for the content.
            String hash = null;
            try {
                MessageDigest sha1 = MessageDigest.getInstance("SHA-1");
                byte[] hashBytes = sha1.digest(content);
                hash = bytesToHex(hashBytes);

            } catch (NoSuchAlgorithmException e) {
                System.out.println("ERROR : " + (e.getStackTrace()));
            }

            // Split hash into folder + filename
            assert hash != null;
            String TreeFolderName = hash.substring(0, 2);
            String blobFilename = hash.substring(2);

            // Create folder inside .knot/objects if not exists
            Path objectDir = Paths.get("knot", "objects", TreeFolderName);

            try {
                Files.createDirectories(objectDir);
            } catch (IOException e) {
                System.out.println("ERROR : " + (e.getStackTrace()));
            }

            Path objectFile = objectDir.resolve(blobFilename);

            try {
                if (!Files.exists(objectFile)) {
                    Files.write(objectFile, compressedContent);
                    System.out.println("Added blob: " + hash);
                } else {
                    System.out.println("Blob already exists: " + hash);
                }
            } catch (IOException e) {
                System.out.println("ERROR : " + Arrays.toString(e.getStackTrace()));
            }

            // add to index file as well.
            Path indexPath = Paths.get("knot", "index");

            try {
                if (!Files.exists(indexPath)) {
                    Files.createFile(indexPath);
                }
                String line = hash + " " + fileName + System.lineSeparator();
                Files.write(indexPath, line.getBytes(), StandardOpenOption.APPEND);
            } catch (IOException e) {
                System.out.println("ERROR : " + e.getStackTrace());
            }

            blobHashes.put(filePath.toString(), hash);
        }
    }

    /**
     * Loads the .knotignore file (if it exists) and returns the patterns to ignore.
     * The ignore patterns are stored as a set for faster lookups.
     *
     * @return Set of patterns to ignore
     */
    private Set<String> loadKnotIgnore() {
        Set<String> ignorePatterns = new HashSet<>();
        Path knotIgnorePath = Paths.get(".knotignore");

        if (Files.exists(knotIgnorePath)) {
            try {
                // Read each line from .knotignore and add it to the set of patterns to ignore.
                List<String> ignoreLines = Files.readAllLines(knotIgnorePath);
                for (String line : ignoreLines) {
                    if (!line.trim().isEmpty()) {
                        ignorePatterns.add(line.trim());
                    }
                }
            } catch (IOException e) {
                System.out.println("Error reading .knotignore: " + e.getMessage());
            }
        }

        return ignorePatterns;
    }

    /**
     * Checks whether a file should be ignored based on .knotignore patterns.
     *
     * @param filePath       The file path to check
     * @param ignorePatterns The set of patterns to ignore
     * @return true if the file should be ignored, false otherwise
     */

    private boolean shouldIgnore(String filePath, Set<String> ignorePatterns) {
        for (String pattern : ignorePatterns) {
            if (filePath.contains(pattern)) {
                return true;  // Ignore the file if it matches any pattern
            }
        }
        return false;
    }
}
