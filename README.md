# butters-password-manager

A simple Java CLI password manager.

## What it does

- Encrypts vault files with AES-GCM
- Uses PBKDF2 for master password key derivation
- Supports multiple vaults
- Includes a built-in password generator
- Runs in interactive command mode

## Commands

- `create-vault`
- `switch-vault`
- `list-vaults`
- `delete-vault`
- `add`
- `get`
- `list`
- `remove`
- `generate`
- `help`
- `exit`

## Requirements

- Java 17+
- Maven is optional

## Build (without Maven)

From the project root:

```bash
mkdir -p out
javac -d out $(find src/main/java -name "*.java")
```

## Run

Start interactive mode:

```bash
java -cp out com.devbuttah.bpm.App
```

Then type commands, for example:

```text
create-vault
add
list
exit
```

Run a single command directly:

```bash
java -cp out com.devbuttah.bpm.App <command> [vaultName]
```

Example:

```bash
java -cp out com.devbuttah.bpm.App list-vaults
```

## Packaged build

Create the runnable jar and app files:

```bash
./scripts/build-app.sh
```

Output:

- `dist/butters-password-manager.jar`
- `dist/app-image/ButtersPasswordManager`
- `dist/ButtersPasswordManager`

Start packaged app:

```bash
./dist/ButtersPasswordManager
```

## Vault location

Default location:

- `~/.butters-password-manager/vaults/<vaultName>.vault`

Optional override:

```bash
BPM_VAULT_DIR=/tmp/bpm-vaults java -cp out com.devbuttah.bpm.App
```

## Notes

- Deleting a vault requires the vault master password and confirmation.
- If no vault is selected, the prompt shows `bpm[none]>`.
