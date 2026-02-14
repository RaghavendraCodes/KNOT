package org.example.commands;

import java.io.IOException;
import java.security.NoSuchAlgorithmException;

public class KnotCommand implements Command {

    @Override
    public void execute(String[] args) {
        System.out.println("""
                 _  ___   _  ___ _____\s
                | |/ / \\ | |/ _ \\_   _|
                | ' /|  \\| | | | || | \s
                | . \\| |\\  | |_| || | \s
                |_|\\_\\_| \\_|\\___/ |_| \s
                                      \s
                A mini version control system. \s
                Inspired by Git. \s
                Built to understand how it works.\s 
                """);
    }
}
