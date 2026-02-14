package org.example.commands;


import java.nio.charset.StandardCharsets;

import static org.example.utils.Decompress.getDecompressedObject;

public class DecompressCommand implements Command {

    @Override
    public void execute(String[] args) {

        if (args.length == 0) {
            System.out.println("Usage: knot decomp <sha_or_filename>");
            return;
        }

        String blobName = args[0];

        byte[] content = getDecompressedObject(blobName);
        String text = new String(content, StandardCharsets.UTF_8);
        System.out.println(text);
    }
}
