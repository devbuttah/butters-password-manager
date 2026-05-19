# butters-password-manager

Open-source, simple CLI password manager written in Java.

## Features

- Encrypted local vault using `AES/GCM/NoPadding`
- Master password key derivation using `PBKDF2WithHmacSHA256`
- Interactive command mode (app stays open and accepts typed commands)
- Multi-vault support (create/switch/list/delete vaults)
- Vault deletion requires master password + explicit warning + confirmation
- When current vault is deleted, app auto-switches to another existing vault if available
- Commands: `switch-vault`, `create-vault`, `list-vaults`, `delete-vault`, `add`, `get`, `list`, `remove`, `generate`, `help`, `exit`
- Built-in secure password generator
- Vault files stored at `~/.butters-password-manager/vaults/<vaultName>.vault` by default
- Optional override with env var: `BPM_VAULT_DIR=/custom/path`

## Requirements

- Java 17+
- Maven optional (only for Maven-based run flow)

## Build (No Maven)

From the project root:

```bash
mkdir -p out
javac -d out $(find src/main/java -name "*.java")
```

## Build App Artifacts

Create a runnable JAR and native app image:

```bash
./scripts/build-app.sh
```

Outputs:

- `dist/butters-password-manager.jar`
- `dist/app-image/ButtersPasswordManager` (native app folder)
- `dist/ButtersPasswordManager` (safe launcher script)

Open the packaged app:

```bash
./dist/ButtersPasswordManager
```

## Run

Start interactive mode (recommended):

```bash
java -cp out com.butters.passwordmanager.App
```

Then type commands at the prompt, for example:

```text
list
help
exit
```

Use custom vault directory (optional):

```bash
BPM_VAULT_DIR=/tmp/bpm-vaults java -cp out com.butters.passwordmanager.App
```

Run one command directly:

```bash
java -cp out com.butters.passwordmanager.App <command> [vaultName]
```

Examples:

```bash
java -cp out com.butters.passwordmanager.App create-vault
java -cp out com.butters.passwordmanager.App add personal
java -cp out com.butters.passwordmanager.App list-vaults
java -cp out com.butters.passwordmanager.App delete-vault
```

## Run (Maven, Optional)

```bash
mvn -q compile
mvn -q exec:java
mvn -q exec:java -Dexec.args="list-vaults"
```

## Notes

- This is intentionally simple and local-first.
- In non-interactive terminals, password prompts may be visible because Java console masking is unavailable.
