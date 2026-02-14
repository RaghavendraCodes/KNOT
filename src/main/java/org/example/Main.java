package org.example;

import org.example.commands.*;

import java.util.Arrays;

public class Main {
    public static void main(String[] args) {
        if(args.length == 0) {
            System.out.println("KNOT: no command provided. Try 'knot help'");
            return;
        }

        String command = args[0];
        String[] commandArgs = Arrays.copyOfRange(args, 1, args.length);

        switch (command) {
            case "init":
                new InitCommand().execute(commandArgs);
                break;
            case "help":
                new HelpCommand().execute(commandArgs);
                break;
            case "--version":
                new VersionCommand().execute(commandArgs);
                break;
            case "--feature":
                new FeatureCommand().execute(commandArgs);
                break;
            case "add":
                new AddCommand().execute(commandArgs);
                break;
            case "knot":
                new KnotCommand().execute(commandArgs);
                break;
            case "cat":
                new DecompressCommand().execute(commandArgs);
                break;
            case "commit":
                new CommitCommand().execute(commandArgs);
                break;
            case "status":
                new StatusCommand().execute(commandArgs);
                break;
            case "stepback":
                new CheckoutCommand().execute(commandArgs);
            default:
                System.out.println("Unknown command : " + command + "\nUse knot help for list of commands.");
                break;
        }
    }
}