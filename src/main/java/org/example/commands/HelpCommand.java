package org.example.commands;

public class HelpCommand implements Command {
    @Override
    public void execute(String[] args) {
        System.out.println("""
        KNOT - Lightweight Version Control System

        Available commands:
          init                Initialize a new repository
          add <file>          Stage a file for commit
          commit -m <msg>     Commit staged changes
          status              Show current repo status
          log                 Show commit history
        """);
    }

}
