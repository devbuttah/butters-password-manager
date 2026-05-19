package com.butters.passwordmanager.cli;

import com.butters.passwordmanager.crypto.CryptoService;
import com.butters.passwordmanager.model.EncryptedVaultFile;
import com.butters.passwordmanager.model.VaultData;
import com.butters.passwordmanager.model.VaultEntry;
import com.butters.passwordmanager.service.PasswordGeneratorService;
import com.butters.passwordmanager.service.VaultContextService;
import com.butters.passwordmanager.storage.VaultCodec;
import com.butters.passwordmanager.storage.VaultRepository;

import java.io.Console;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.time.Instant;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Scanner;

public class PasswordManagerCli {
    private static final String DEFAULT_VAULT_NAME = "default";

    private final Scanner input = new Scanner(System.in);
    private final CryptoService cryptoService = new CryptoService();
    private final VaultCodec vaultCodec = new VaultCodec();
    private final PasswordGeneratorService passwordGenerator = new PasswordGeneratorService();
    private final VaultContextService vaultContext;

    public PasswordManagerCli() {
        Path vaultDir = resolveVaultsDir();
        this.vaultContext = new VaultContextService(vaultDir, DEFAULT_VAULT_NAME);
    }

    public void run(String[] args) {
        vaultContext.initialize();

        if (args.length == 0) {
            runInteractive();
            return;
        }

        String command = args[0].toLowerCase();
        if (args.length >= 2) {
            vaultContext.setCurrentVaultName(args[1]);
        }

        try {
            if (!executeCommand(command)) {
                printUsage();
            }
        } catch (Exception ex) {
            System.err.println("Error: " + ex.getMessage());
        }
    }

    private void runInteractive() {
        System.out.println("Butters Password-Manager");
        System.out.println("Type 'help' to see commands.");
        while (true) {
            System.out.print("bpm[" + vaultContext.promptVaultLabel() + "]> ");
            String raw = input.nextLine().trim();
            if (raw.isEmpty()) {
                continue;
            }

            String command = raw.toLowerCase();
            if (command.equals("quit") || command.equals("exit")) {
                return;
            }

            try {
                boolean handled = executeCommand(command);
                if (!handled) {
                    System.out.println("Unknown command. Type 'help' to see commands.");
                }
            } catch (Exception ex) {
                System.err.println("Error: " + ex.getMessage());
            }

            System.out.println();
        }
    }

    private boolean executeCommand(String command) throws IOException, GeneralSecurityException {
        switch (command) {
            case "add" -> add();
            case "get" -> get();
            case "list" -> list();
            case "remove" -> remove();
            case "generate" -> generate();
            case "switch-vault" -> switchVault();
            case "create-vault" -> createVault();
            case "list-vaults" -> listVaults();
            case "delete-vault" -> deleteVault();
            case "help" -> printUsage();
            default -> {
                return false;
            }
        }

        return true;
    }

    private void switchVault() {
        System.out.print("Vault name to switch to: ");
        String requested = vaultContext.sanitizeVaultName(input.nextLine().trim());
        vaultContext.setCurrentVaultName(requested);

        if (Files.exists(vaultContext.vaultPathForName(requested))) {
            System.out.println("Switched to vault: " + requested);
        } else {
            System.out.println("Switched to vault: " + requested + " (not created yet). Use create-vault.");
        }
    }

    private void createVault() throws IOException, GeneralSecurityException {
        System.out.print("New vault name: ");
        String requested = vaultContext.sanitizeVaultName(input.nextLine().trim());
        Path path = vaultContext.vaultPathForName(requested);

        if (Files.exists(path)) {
            throw new IllegalArgumentException("Vault already exists: " + requested);
        }

        VaultRepository repository = new VaultRepository(path, cryptoService, vaultCodec);
        char[] password = null;
        char[] confirm = null;
        try {
            password = promptForPassword("Set master password for '" + requested + "': ");
            confirm = promptForPassword("Confirm master password: ");

            if (!String.valueOf(password).equals(String.valueOf(confirm))) {
                throw new IllegalArgumentException("Passwords do not match.");
            }

            repository.createNewVault(password);
        } finally {
            wipe(password);
            wipe(confirm);
        }

        vaultContext.setCurrentVaultName(requested);
        System.out.println("Vault created and selected: " + requested);
        System.out.println("Path: " + path);
    }

    private void listVaults() throws IOException {
        List<String> vaults = vaultContext.discoverVaultNames();
        if (vaults.isEmpty()) {
            System.out.println("No vaults found.");
            return;
        }

        for (String vault : vaults) {
            String marker = vault.equals(vaultContext.getCurrentVaultName()) ? "*" : " ";
            System.out.println(marker + " " + vault);
        }
    }

    private void deleteVault() throws IOException, GeneralSecurityException {
        System.out.print("Vault name to delete (current: " + vaultContext.promptVaultLabel() + "): ");
        String raw = input.nextLine().trim();

        if (raw.isEmpty() && !vaultContext.isCurrentVaultSelected()) {
            throw new IllegalStateException("No vault selected. Use switch-vault or create-vault.");
        }

        String targetVault = raw.isEmpty()
                ? vaultContext.getCurrentVaultName()
                : vaultContext.sanitizeVaultName(raw);

        Path targetPath = vaultContext.vaultPathForName(targetVault);
        if (!Files.exists(targetPath)) {
            throw new IllegalArgumentException("Vault does not exist: " + targetVault);
        }

        System.out.println("WARNING: This will permanently delete the vault file and all credentials in it.");
        System.out.println("Target vault: " + targetVault);
        System.out.println("Path: " + targetPath);
        System.out.println("Master password is required to delete this vault.");

        char[] master = null;
        try {
            VaultRepository targetRepository = new VaultRepository(targetPath, cryptoService, vaultCodec);
            master = promptForPassword("Master password for '" + targetVault + "': ");
            loadVault(targetRepository, master);
        } finally {
            wipe(master);
        }

        System.out.print("Type the vault name to confirm: ");
        String nameConfirm = input.nextLine().trim();
        if (!targetVault.equals(nameConfirm)) {
            System.out.println("Confirmation failed. Vault was not deleted.");
            return;
        }

        System.out.print("Type DELETE to permanently remove this vault: ");
        String deleteConfirm = input.nextLine().trim();
        if (!"DELETE".equals(deleteConfirm)) {
            System.out.println("Confirmation failed. Vault was not deleted.");
            return;
        }

        Files.delete(targetPath);
        System.out.println("Vault deleted: " + targetVault);

        if (targetVault.equals(vaultContext.getCurrentVaultName())) {
            vaultContext.selectAfterDeletingCurrentVault();
            if (vaultContext.isCurrentVaultSelected()) {
                System.out.println("Switched to remaining vault: " + vaultContext.getCurrentVaultName());
            } else {
                System.out.println("No vaults left. Context reset to: " + VaultContextService.NO_VAULT_SELECTED);
            }
        }
    }

    private void add() throws IOException, GeneralSecurityException {
        VaultRepository repository = repositoryForCurrentVault();
        requireExistingVault(repository);

        char[] master = null;
        char[] secret = null;
        try {
            master = promptForPassword("Master password: ");
            VaultData data = loadVault(repository, master);

            System.out.print("Service: ");
            String service = input.nextLine().trim();
            System.out.print("Username: ");
            String username = input.nextLine().trim();

            String mode = promptChoice("Store password: [1] manual, [2] generate", "1", "2");
            if ("2".equals(mode)) {
                String generated = generatePasswordInteractive();
                secret = generated.toCharArray();
                System.out.println("Generated password: " + generated);
            } else {
                secret = promptForPassword("Password to store: ");
            }

            System.out.print("Notes (optional): ");
            String notes = input.nextLine().trim();

            String now = Instant.now().toString();
            Optional<VaultEntry> existing = data.getEntries().stream()
                    .filter(e -> e.getService().equalsIgnoreCase(service)
                            && e.getUsername().equalsIgnoreCase(username))
                    .findFirst();

            if (existing.isPresent()) {
                VaultEntry entry = existing.get();
                entry.setPassword(String.valueOf(secret));
                entry.setNotes(notes);
                entry.setUpdatedAt(now);
                System.out.println("Updated existing entry.");
            } else {
                data.getEntries().add(new VaultEntry(service, username, String.valueOf(secret), notes, now, now));
                System.out.println("Added new entry.");
            }

            EncryptedVaultFile encrypted = repository.readEncryptedFile();
            repository.save(data, master, cryptoService.decode(encrypted.getSalt()), encrypted.getIterations());
        } finally {
            wipe(master);
            wipe(secret);
        }
    }

    private void get() throws IOException, GeneralSecurityException {
        VaultRepository repository = repositoryForCurrentVault();
        requireExistingVault(repository);

        System.out.print("Service: ");
        String service = input.nextLine().trim();

        char[] master = null;
        try {
            master = promptForPassword("Master password: ");
            VaultData data = loadVault(repository, master);

            List<VaultEntry> matches = data.getEntries().stream()
                    .filter(e -> e.getService().equalsIgnoreCase(service))
                    .toList();

            if (matches.isEmpty()) {
                System.out.println("No entries found for service: " + service);
                return;
            }

            for (VaultEntry entry : matches) {
                System.out.println();
                System.out.println("-------");
                System.out.println("Service:  " + entry.getService());
                System.out.println("Username: " + entry.getUsername());
                System.out.println("Password: " + entry.getPassword());
                System.out.println("Notes:    " + nullSafe(entry.getNotes()));
                System.out.println("Updated:  " + nullSafe(entry.getUpdatedAt()));
                System.out.println("-------");
            }
        } finally {
            wipe(master);
        }
    }

    private void list() throws IOException, GeneralSecurityException {
        VaultRepository repository = repositoryForCurrentVault();
        requireExistingVault(repository);

        char[] master = null;
        try {
            master = promptForPassword("Master password: ");
            VaultData data = loadVault(repository, master);

            if (data.getEntries().isEmpty()) {
                System.out.println("Vault is empty.");
                return;
            }

            data.getEntries().stream()
                    .sorted(Comparator.comparing(VaultEntry::getService, String.CASE_INSENSITIVE_ORDER)
                            .thenComparing(VaultEntry::getUsername, String.CASE_INSENSITIVE_ORDER))
                    .forEach(entry -> System.out.println(entry.getService() + " | " + entry.getUsername()));
        } finally {
            wipe(master);
        }
    }

    private void remove() throws IOException, GeneralSecurityException {
        VaultRepository repository = repositoryForCurrentVault();
        requireExistingVault(repository);

        System.out.print("Service: ");
        String service = input.nextLine().trim();
        System.out.print("Username: ");
        String username = input.nextLine().trim();

        char[] master = null;
        try {
            master = promptForPassword("Master password: ");
            VaultData data = loadVault(repository, master);

            boolean removed = data.getEntries().removeIf(entry ->
                    entry.getService().equalsIgnoreCase(service)
                            && entry.getUsername().equalsIgnoreCase(username));

            if (!removed) {
                System.out.println("No matching entry found.");
                return;
            }

            EncryptedVaultFile encrypted = repository.readEncryptedFile();
            repository.save(data, master, cryptoService.decode(encrypted.getSalt()), encrypted.getIterations());
            System.out.println("Entry removed.");
        } finally {
            wipe(master);
        }
    }

    private void generate() {
        String password = generatePasswordInteractive();
        System.out.println("Generated password: " + password);
    }

    private VaultData loadVault(VaultRepository repository, char[] masterPassword)
            throws IOException, GeneralSecurityException {
        try {
            return repository.load(masterPassword);
        } catch (GeneralSecurityException ex) {
            if (cryptoService.isWrongPasswordError(ex)) {
                throw new IllegalArgumentException("Could not decrypt vault. Wrong password or corrupted vault.");
            }
            throw ex;
        }
    }

    private VaultRepository repositoryForCurrentVault() throws IOException {
        return vaultContext.repositoryForCurrentVault(cryptoService, vaultCodec);
    }

    private void requireExistingVault(VaultRepository repository) {
        if (!repository.exists()) {
            throw new IllegalStateException("Vault does not exist. Please create one with 'create-vault'.");
        }
    }

    private String generatePasswordInteractive() {
        int length = promptInt("Password length (8-128, default 20): ", 20, 8, 128);
        boolean includeUpper = promptYesNo("Include uppercase letters? [Y/n]: ", true);
        boolean includeDigits = promptYesNo("Include digits? [Y/n]: ", true);
        boolean includeSymbols = promptYesNo("Include symbols? [Y/n]: ", true);
        return passwordGenerator.generate(length, true, includeUpper, includeDigits, includeSymbols);
    }

    private int promptInt(String prompt, int defaultValue, int minValue, int maxValue) {
        while (true) {
            System.out.print(prompt);
            String line = input.nextLine().trim();
            if (line.isEmpty()) {
                return defaultValue;
            }
            try {
                int value = Integer.parseInt(line);
                if (value < minValue || value > maxValue) {
                    System.out.println("Enter a number between " + minValue + " and " + maxValue + ".");
                    continue;
                }
                return value;
            } catch (NumberFormatException ex) {
                System.out.println("Enter a valid number.");
            }
        }
    }

    private boolean promptYesNo(String prompt, boolean defaultYes) {
        while (true) {
            System.out.print(prompt);
            String value = input.nextLine().trim().toLowerCase();
            if (value.isEmpty()) {
                return defaultYes;
            }
            if (value.equals("y") || value.equals("yes")) {
                return true;
            }
            if (value.equals("n") || value.equals("no")) {
                return false;
            }
            System.out.println("Please answer y or n.");
        }
    }

    private String promptChoice(String prompt, String optionOne, String optionTwo) {
        while (true) {
            System.out.print(prompt + ": ");
            String choice = input.nextLine().trim();
            if (choice.equals(optionOne) || choice.equals(optionTwo)) {
                return choice;
            }
            System.out.println("Please choose " + optionOne + " or " + optionTwo + ".");
        }
    }

    private char[] promptForPassword(String prompt) {
        Console console = System.console();
        if (console != null) {
            char[] value = console.readPassword(prompt);
            if (value == null) {
                throw new IllegalStateException("No password input received.");
            }
            return value;
        }

        System.out.print(prompt);
        return input.nextLine().toCharArray();
    }

    private void wipe(char[] value) {
        if (value == null) {
            return;
        }
        Arrays.fill(value, (char) 0);
    }

    private String nullSafe(String value) {
        return value == null ? "" : value;
    }

    private Path resolveVaultsDir() {
        String override = System.getenv("BPM_VAULT_DIR");
        if (override != null && !override.trim().isEmpty()) {
            return Path.of(override.trim());
        }
        return Path.of(System.getProperty("user.home"), ".butters-password-manager", "vaults");
    }

    private void printUsage() {
        System.out.println("Commands:");
        System.out.println("  switch-vault  Select active vault name");
        System.out.println("  create-vault  Create a new vault by name");
        System.out.println("  list-vaults   List vaults");
        System.out.println("  delete-vault  Delete a vault (with confirmation)");
        System.out.println("  add           Add or update credential");
        System.out.println("  get           Show credentials by service");
        System.out.println("  list          List saved service/username pairs");
        System.out.println("  remove        Remove credential by service+username");
        System.out.println("  generate      Generate a strong password");
        System.out.println("  help          Show this command list");
        System.out.println("  exit          Quit interactive mode");
    }
}
