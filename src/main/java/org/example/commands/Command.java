package org.example.commands;

import java.io.IOException;
import java.security.NoSuchAlgorithmException;

public interface Command {
    void execute(String[] args) throws IOException, NoSuchAlgorithmException;
}
