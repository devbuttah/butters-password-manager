package com.butters.passwordmanager.storage;

import com.butters.passwordmanager.crypto.CryptoService;
import com.butters.passwordmanager.model.EncryptedVaultFile;
import com.butters.passwordmanager.model.VaultData;

import javax.crypto.SecretKey;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.util.List;

public class VaultRepository {
    private static final int FILE_VERSION = 1;

    private final Path vaultPath;
    private final CryptoService cryptoService;
    private final VaultCodec vaultCodec;

    public VaultRepository(Path vaultPath, CryptoService cryptoService, VaultCodec vaultCodec) {
        this.vaultPath = vaultPath;
        this.cryptoService = cryptoService;
        this.vaultCodec = vaultCodec;
    }

    public boolean exists() {
        return Files.exists(vaultPath);
    }

    public Path getVaultPath() {
        return vaultPath;
    }

    public void createNewVault(char[] masterPassword) throws IOException, GeneralSecurityException {
        if (exists()) {
            throw new IllegalStateException("Vault already exists: " + vaultPath);
        }

        save(new VaultData(), masterPassword, null, CryptoService.DEFAULT_ITERATIONS);
    }

    public VaultData load(char[] masterPassword) throws IOException, GeneralSecurityException {
        if (!exists()) {
            throw new IllegalStateException("Vault does not exist. Please create one with 'create-vault'.");
        }

        String fileContents = Files.readString(vaultPath, StandardCharsets.UTF_8);
        EncryptedVaultFile encryptedFile = parseEncryptedFile(fileContents);
        byte[] salt = cryptoService.decode(encryptedFile.getSalt());
        byte[] iv = cryptoService.decode(encryptedFile.getIv());
        byte[] ciphertext = cryptoService.decode(encryptedFile.getCipherText());

        SecretKey key = cryptoService.deriveKey(masterPassword, salt, encryptedFile.getIterations());
        String plaintext = cryptoService.decrypt(ciphertext, key, iv);
        VaultData data = vaultCodec.deserialize(plaintext);
        if (data.getEntries() == null) {
            data.setEntries(new java.util.ArrayList<>());
        }
        return data;
    }

    public void save(VaultData data, char[] masterPassword, byte[] existingSalt, int iterations)
            throws IOException, GeneralSecurityException {
        byte[] salt = existingSalt != null ? existingSalt : cryptoService.randomSalt();
        byte[] iv = cryptoService.randomIv();
        SecretKey key = cryptoService.deriveKey(masterPassword, salt, iterations);

        byte[] ciphertext = cryptoService.encrypt(vaultCodec.serialize(data), key, iv);

        EncryptedVaultFile file = new EncryptedVaultFile();
        file.setVersion(FILE_VERSION);
        file.setIterations(iterations);
        file.setSalt(cryptoService.encode(salt));
        file.setIv(cryptoService.encode(iv));
        file.setCipherText(cryptoService.encode(ciphertext));

        Files.createDirectories(vaultPath.getParent());
        Files.writeString(vaultPath, formatEncryptedFile(file), StandardCharsets.UTF_8);
    }

    public EncryptedVaultFile readEncryptedFile() throws IOException {
        String fileContents = Files.readString(vaultPath, StandardCharsets.UTF_8);
        return parseEncryptedFile(fileContents);
    }

    private String formatEncryptedFile(EncryptedVaultFile file) {
        return String.join("\n",
                "BPM-ENC-1",
                String.valueOf(file.getVersion()),
                String.valueOf(file.getIterations()),
                file.getSalt(),
                file.getIv(),
                file.getCipherText()
        ) + "\n";
    }

    private EncryptedVaultFile parseEncryptedFile(String content) {
        List<String> lines = content.lines().toList();
        if (lines.size() < 6 || !"BPM-ENC-1".equals(lines.get(0))) {
            throw new IllegalArgumentException("Invalid encrypted vault file format.");
        }

        EncryptedVaultFile file = new EncryptedVaultFile();
        file.setVersion(Integer.parseInt(lines.get(1)));
        file.setIterations(Integer.parseInt(lines.get(2)));
        file.setSalt(lines.get(3));
        file.setIv(lines.get(4));
        file.setCipherText(lines.get(5));
        return file;
    }
}
