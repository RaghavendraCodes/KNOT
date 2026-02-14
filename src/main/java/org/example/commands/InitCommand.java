package org.example.commands;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

public class InitCommand implements Command{
    @Override
    public void execute(String[] args) {
        Path repo = Paths.get("./knot");
        try {
            Files.createFile(Path.of(".knotignore"));
        } catch (IOException e) {
            System.out.println(e);
        }
        try {
            if(Files.exists(repo)) {
                System.out.println("Repository already exists.");
                return;
            }
            Files.createDirectories(repo.resolve("objects"));
            Files.createDirectories(repo.resolve("refs"));
            Files.writeString(repo.resolve("HEAD"), "ref: refs/main");
            Files.writeString(repo.resolve("index"), "");
            System.out.println("Initialized empty Knot repository in " + repo.toAbsolutePath());
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }
}
