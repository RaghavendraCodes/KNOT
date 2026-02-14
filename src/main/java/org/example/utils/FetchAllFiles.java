package org.example.utils;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

public class FetchAllFiles {
    public static List<String> fetchAllFilesFromPath(String[] fileNames) {
        List<String> filesToAdd = new ArrayList<>();
        for (String fileName : fileNames) {
            try {
                if (fileName.equals(".")) {
                    // Add all files in current directory recursively
                    Files.walk(Paths.get("."))
                            .filter(Files::isRegularFile)
                            .filter(p -> !p.toString().startsWith("./knot") && !p.toString().startsWith(".\\knot")) // ignore directories
                            .forEach(p -> filesToAdd.add(p.toString()));
                } else {
                    filesToAdd.add(fileName);
                }
            } catch (IOException e) {
                System.out.println("ERROR : " + e.getStackTrace());
            }
        }
    return filesToAdd;
    }
}
