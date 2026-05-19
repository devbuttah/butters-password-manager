package com.butters.passwordmanager.service;

import com.butters.passwordmanager.crypto.CryptoService;
import com.butters.passwordmanager.storage.VaultCodec;
import com.butters.passwordmanager.storage.VaultRepository;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

public class VaultContextService {
    public static final String NO_VAULT_SELECTED = "none";

    private final Path vaultsDir;
    private final String defaultVaultName;
    private String currentVaultName = NO_VAULT_SELECTED;

    public VaultContextService(Path vaultsDir, String defaultVaultName) {
        this.vaultsDir = vaultsDir;
        this.defaultVaultName = defaultVaultName;
    }

    public void initialize() {
        try {
            List<String> vaults = discoverVaultNames();
            if (vaults.isEmpty()) {
                currentVaultName = NO_VAULT_SELECTED;
                return;
            }
            if (vaults.contains(defaultVaultName)) {
                currentVaultName = defaultVaultName;
                return;
            }
            currentVaultName = vaults.get(0);
        } catch (IOException ex) {
            currentVaultName = NO_VAULT_SELECTED;
            System.err.println("Warning: could not read vault directory. Using no-vault context.");
        }
    }

    public String getCurrentVaultName() {
        return currentVaultName;
    }

    public void setCurrentVaultName(String vaultName) {
        currentVaultName = sanitizeVaultName(vaultName);
    }

    public boolean isCurrentVaultSelected() {
        return !NO_VAULT_SELECTED.equals(currentVaultName);
    }

    public String promptVaultLabel() {
        if (!isCurrentVaultSelected()) {
            return NO_VAULT_SELECTED;
        }
        return Files.exists(vaultPathForName(currentVaultName)) ? currentVaultName : NO_VAULT_SELECTED;
    }

    public Path vaultPathForName(String vaultName) {
        return vaultsDir.resolve(vaultName + ".vault");
    }

    public VaultRepository repositoryForCurrentVault(CryptoService cryptoService, VaultCodec vaultCodec) throws IOException {
        Files.createDirectories(vaultsDir);
        return new VaultRepository(vaultPathForName(currentVaultName), cryptoService, vaultCodec);
    }

    public List<String> discoverVaultNames() throws IOException {
        Files.createDirectories(vaultsDir);
        try (Stream<Path> stream = Files.list(vaultsDir)) {
            return stream
                    .filter(path -> Files.isRegularFile(path) && path.getFileName().toString().endsWith(".vault"))
                    .map(path -> path.getFileName().toString())
                    .map(name -> name.substring(0, name.length() - ".vault".length()))
                    .sorted(String.CASE_INSENSITIVE_ORDER)
                    .toList();
        }
    }

    public void selectAfterDeletingCurrentVault() throws IOException {
        List<String> remaining = discoverVaultNames();
        if (remaining.isEmpty()) {
            currentVaultName = NO_VAULT_SELECTED;
        } else {
            currentVaultName = remaining.get(0);
        }
    }

    public String sanitizeVaultName(String raw) {
        String name = raw.trim();
        if (name.isEmpty()) {
            throw new IllegalArgumentException("Vault name cannot be empty.");
        }
        if (!name.matches("[A-Za-z0-9._-]+")) {
            throw new IllegalArgumentException("Vault name can only contain letters, numbers, dot, underscore, and dash.");
        }
        return name;
    }
}
