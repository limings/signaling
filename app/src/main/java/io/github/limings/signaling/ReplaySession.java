package io.github.limings.signaling;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

final class ReplaySession {
    private static final int MAX_BYTES = 1024 * 1024;
    private static final int MAX_ENTRIES = 2000;
    static final int MAX_DURATION_MS = 24 * 60 * 60 * 1000;

    enum Kind {
        PARAMETER("parameter"), SIGNAL("signal"), EVENT("event");

        final String wireName;

        Kind(String wireName) {
            this.wireName = wireName;
        }

        static Kind parse(String name) throws JSONException {
            for (Kind kind : values()) {
                if (kind.wireName.equals(name)) {
                    return kind;
                }
            }
            throw new JSONException("Unknown kind: " + name);
        }
    }

    static final class Entry {
        final int atMs;
        final Kind kind;
        final String key;
        final String title;
        final String context;
        final String value;
        final String detail;

        private Entry(JSONObject json) throws JSONException {
            atMs = integer(json, "atMs", 0, MAX_DURATION_MS);
            kind = Kind.parse(requiredText(json, "kind", 16));
            title = requiredText(json, "title", 120);
            context = optionalText(json, "context", 160);
            detail = optionalText(json, "detail", 2000);
            key = kind == Kind.PARAMETER ? requiredText(json, "key", 80) : "";
            value = kind == Kind.PARAMETER ? requiredText(json, "value", 160) : "";
        }

        String displayValue() {
            if (kind != Kind.PARAMETER || context.isEmpty()) {
                return kind == Kind.PARAMETER ? value : context;
            }
            return value + "  ·  " + context;
        }
    }

    final String title;
    final List<Entry> entries;
    private final byte[] document;

    private ReplaySession(String title, List<Entry> entries, byte[] document) {
        this.title = title;
        this.entries = Collections.unmodifiableList(entries);
        this.document = document;
    }

    static ReplaySession read(ReplaySource source) throws IOException, JSONException {
        byte[] bytes;
        try (InputStream input = source.open();
             ByteArrayOutputStream buffer = new ByteArrayOutputStream()) {
            if (input == null) {
                throw new IOException("The document could not be opened.");
            }
            byte[] chunk = new byte[8192];
            int length;
            while ((length = input.read(chunk)) != -1) {
                if (buffer.size() + length > MAX_BYTES) {
                    throw new IOException("The document exceeds 1 MiB.");
                }
                buffer.write(chunk, 0, length);
            }
            bytes = buffer.toByteArray();
        }

        String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
        if (text.startsWith("\uFEFF")) {
            text = text.substring(1);
        }
        JSONTokener parser = new JSONTokener(text);
        Object value = parser.nextValue();
        if (!(value instanceof JSONObject) || parser.nextClean() != '\0') {
            throw new JSONException("Expected one JSON object.");
        }

        JSONObject json = (JSONObject) value;
        integer(json, "version", 1, 1);
        String title = requiredText(json, "title", 120);
        JSONArray records = json.getJSONArray("entries");
        if (records.length() > MAX_ENTRIES) {
            throw new JSONException("The session exceeds 2000 entries.");
        }

        List<Entry> entries = new ArrayList<>(records.length());
        int previousTime = 0;
        for (int index = 0; index < records.length(); index++) {
            try {
                Entry entry = new Entry(records.getJSONObject(index));
                if (entry.atMs < previousTime) {
                    throw new JSONException("atMs must be in ascending order.");
                }
                previousTime = entry.atMs;
                entries.add(entry);
            } catch (JSONException error) {
                throw new JSONException("Entry " + (index + 1) + ": " + error.getMessage());
            }
        }
        return new ReplaySession(title, entries, bytes);
    }

    int durationMs() {
        return entries.isEmpty() ? 0 : entries.get(entries.size() - 1).atMs;
    }

    void writeTo(OutputStream output) throws IOException {
        output.write(document);
    }

    private static int integer(JSONObject json, String field, int minimum, int maximum)
            throws JSONException {
        Object value = json.get(field);
        if (value instanceof Integer || value instanceof Long) {
            long number = ((Number) value).longValue();
            if (number >= minimum && number <= maximum) {
                return (int) number;
            }
        }
        throw new JSONException(field + " must be an integer between " + minimum + " and " + maximum + ".");
    }

    private static String requiredText(JSONObject json, String field, int maximum) throws JSONException {
        String value = optionalText(json, field, maximum);
        if (value.trim().isEmpty()) {
            throw new JSONException(field + " is required.");
        }
        return value;
    }

    private static String optionalText(JSONObject json, String field, int maximum) throws JSONException {
        if (!json.has(field)) {
            return "";
        }
        Object value = json.get(field);
        if (!(value instanceof String) || ((String) value).length() > maximum) {
            throw new JSONException(field + " must be text of at most " + maximum + " characters.");
        }
        return (String) value;
    }
}
