package com.butters.passwordmanager;

import com.butters.passwordmanager.cli.PasswordManagerCli;

public class App {
    public static void main(String[] args) {
        new PasswordManagerCli().run(args);
    }
}
