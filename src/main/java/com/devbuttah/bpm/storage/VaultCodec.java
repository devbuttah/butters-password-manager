package com.butters.passwordmanager.storage;

import com.butters.passwordmanager.model.VaultData;
import com.butters.passwordmanager.model.VaultEntry;

import java.util.ArrayList;
import java.util.List;

public class VaultCodec {
    private static final String HEADER = "BPM-VAULT-1";

    public String serialize(VaultData data) {
        StringBuilder sb = new StringBuilder();
        sb.append(HEADER).append('\n');

        for (VaultEntry entry : data.getEntries()) {
            sb.append(escape(entry.getService())).append('\t')
                    .append(escape(entry.getUsername())).append('\t')
                    .append(escape(entry.getPassword())).append('\t')
                    .append(escape(entry.getNotes())).append('\t')
                    .append(escape(entry.getCreatedAt())).append('\t')
                    .append(escape(entry.getUpdatedAt())).append('\n');
        }

        return sb.toString();
    }

    public VaultData deserialize(String serialized) {
        String[] lines = serialized.split("\\R", -1);
        if (lines.length == 0 || !HEADER.equals(lines[0])) {
            throw new IllegalArgumentException("Invalid vault format header");
        }

        List<VaultEntry> entries = new ArrayList<>();
        for (int i = 1; i < lines.length; i++) {
            if (lines[i].isEmpty()) {
                continue;
            }

            List<String> fields = splitEscaped(lines[i], '\t');
            if (fields.size() != 6) {
                throw new IllegalArgumentException("Invalid entry format on line " + (i + 1));
            }

            entries.add(new VaultEntry(
                    unescape(fields.get(0)),
                    unescape(fields.get(1)),
                    unescape(fields.get(2)),
                    unescape(fields.get(3)),
                    unescape(fields.get(4)),
                    unescape(fields.get(5))
            ));
        }

        VaultData data = new VaultData();
        data.setEntries(entries);
        return data;
    }

    private String escape(String value) {
        if (value == null) {
            return "";
        }
        return value
                .replace("\\", "\\\\")
                .replace("\t", "\\t")
                .replace("\n", "\\n")
                .replace("\r", "\\r");
    }

    private String unescape(String value) {
        StringBuilder sb = new StringBuilder();
        boolean escaped = false;

        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (!escaped) {
                if (c == '\\') {
                    escaped = true;
                } else {
                    sb.append(c);
                }
                continue;
            }

            switch (c) {
                case 't' -> sb.append('\t');
                case 'n' -> sb.append('\n');
                case 'r' -> sb.append('\r');
                case '\\' -> sb.append('\\');
                default -> sb.append(c);
            }
            escaped = false;
        }

        if (escaped) {
            sb.append('\\');
        }

        return sb.toString();
    }

    private List<String> splitEscaped(String value, char separator) {
        List<String> parts = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean escaped = false;

        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (escaped) {
                current.append('\\').append(c);
                escaped = false;
                continue;
            }

            if (c == '\\') {
                escaped = true;
                continue;
            }

            if (c == separator) {
                parts.add(current.toString());
                current.setLength(0);
                continue;
            }

            current.append(c);
        }

        if (escaped) {
            current.append('\\');
        }
        parts.add(current.toString());
        return parts;
    }
}
