package org.example;

import org.example.cli.Console;
import org.example.core.AuthService;
import org.example.infrastructure.FileWalletStore;
import org.example.server.HealthServer;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) throws IOException {
        if (args.length == 1 && "serve".equals(args[0])) {
            HealthServer.start(8080);
            return;
        }

        var store = new FileWalletStore(Path.of(".finance-data"));
        Console.run(new Scanner(System.in), System.out, new AuthService(store));
    }
}
