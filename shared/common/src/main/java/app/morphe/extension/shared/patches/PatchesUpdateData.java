/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04
 */

package app.morphe.extension.shared.patches;

import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;

import java.io.IOException;
import java.io.Reader;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Pure version/channel policy, independent of Android and network state. */
public final class PatchesUpdateData {
    private static final Pattern VERSION = Pattern.compile(
            "^(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)"
                    + "(?:-([0-9A-Za-z-]+(?:\\.[0-9A-Za-z-]+)*))?"
                    + "(?:\\+([0-9A-Za-z-]+(?:\\.[0-9A-Za-z-]+)*))?$");

    private PatchesUpdateData() {
    }

    public static String defaultChannel(String installed) {
        String[] parts = parse(installed);
        return parts != null && parts[3] != null ? "DEV" : "STABLE";
    }

    private static String[] parse(String version) {
        if (version == null) return null;

        Matcher match = VERSION.matcher(version);
        if (!match.matches()) return null;

        String prerelease = match.group(4);
        if (prerelease != null) {
            for (String identifier : prerelease.split("\\.")) {
                if (numeric(identifier) && identifier.length() > 1 && identifier.charAt(0) == '0') return null;
            }
        }

        return new String[]{match.group(1), match.group(2), match.group(3), prerelease};
    }

    private static boolean numeric(String identifier) {
        for (int index = 0; index < identifier.length(); index++) {
            char character = identifier.charAt(index);
            if (character < '0' || character > '9') return false;
        }
        return true;
    }

    private static int compareNumbers(String first, String second) {
        int length = Integer.compare(first.length(), second.length());
        return length == 0 ? first.compareTo(second) : length;
    }

    /** Null means either version is not SemVer. Build metadata does not affect precedence. */
    public static Integer compareVersions(String first, String second) {
        String[] left = parse(first);
        String[] right = parse(second);
        if (left == null || right == null) return null;
        return compareParsedVersions(left, right);
    }

    private static int compareParsedVersions(String[] left, String[] right) {
        for (int index = 0; index < 3; index++) {
            int comparison = compareNumbers(left[index], right[index]);
            if (comparison != 0) return comparison;
        }

        if (left[3] == null) return right[3] == null ? 0 : 1;
        if (right[3] == null) return -1;

        String[] leftIdentifiers = left[3].split("\\.");
        String[] rightIdentifiers = right[3].split("\\.");
        for (int index = 0; index < Math.min(leftIdentifiers.length, rightIdentifiers.length); index++) {
            String leftIdentifier = leftIdentifiers[index];
            String rightIdentifier = rightIdentifiers[index];
            boolean leftNumeric = numeric(leftIdentifier);
            boolean rightNumeric = numeric(rightIdentifier);
            int comparison;
            if (leftNumeric && rightNumeric) {
                comparison = compareNumbers(leftIdentifier, rightIdentifier);
            } else if (leftNumeric != rightNumeric) {
                comparison = leftNumeric ? -1 : 1;
            } else {
                comparison = leftIdentifier.compareTo(rightIdentifier);
            }
            if (comparison != 0) return comparison;
        }
        return Integer.compare(leftIdentifiers.length, rightIdentifiers.length);
    }

    /** Reads the signed bundle index without retaining the per-release patch catalogs. */
    public static Release selectRelease(String installed, String channel, Reader source) throws IOException {
        if (!"STABLE".equals(channel) && !"DEV".equals(channel)) return null;
        String[] installedParts = parse(installed);
        if (installedParts == null) return null;

        try (JsonReader json = new JsonReader(source)) {
            Release newest = null;
            boolean foundReleases = false;
            json.beginObject();
            while (json.hasNext()) {
                if (!"releases".equals(json.nextName())) {
                    json.skipValue();
                    continue;
                }
                foundReleases = true;
                json.beginArray();
                while (json.hasNext()) {
                    Release entry = readRelease(json);
                    if (entry == null || (entry.prerelease && "STABLE".equals(channel))) continue;
                    String[] version = parse(entry.version);
                    if (version == null || (!entry.prerelease && version[3] != null)) continue;
                    if (compareParsedVersions(version, installedParts) > 0
                            && (newest == null || compareVersions(entry.version, newest.version) > 0)) {
                        newest = entry;
                    }
                }
                json.endArray();
            }
            json.endObject();
            if (!foundReleases || json.peek() != JsonToken.END_DOCUMENT) throw new IOException("Invalid patches index");
            return newest;
        }
    }

    private static Release readRelease(JsonReader json) throws IOException {
        String version = "";
        String url = "";
        String notes = "";
        Boolean prerelease = null;
        json.beginObject();
        while (json.hasNext()) {
            switch (json.nextName()) {
                case "version" -> version = readString(json);
                case "download_url" -> url = readString(json);
                case "description" -> notes = readString(json);
                case "prerelease" -> {
                    if (json.peek() == JsonToken.BOOLEAN) prerelease = json.nextBoolean();
                    else json.skipValue();
                }
                default -> json.skipValue();
            }
        }
        json.endObject();
        // The URL is only a bundle-type check. This notice never opens or downloads it.
        if (prerelease == null || !url.startsWith("https://") || !url.endsWith(".reseam")) return null;
        return new Release(version, prerelease, notes);
    }

    private static String readString(JsonReader json) throws IOException {
        if (json.peek() == JsonToken.STRING) return json.nextString();
        json.skipValue();
        return "";
    }

    public static final class Release {
        public final String version;
        private final boolean prerelease;
        public final String notes;

        private Release(String version, boolean prerelease, String notes) {
            this.version = version;
            this.prerelease = prerelease;
            this.notes = notes;
        }
    }

    /** Bounded plain text: headings, links and bullets remain readable without rendering remote HTML. */
    public static String releaseNotes(String markdown) {
        String notes = markdown.substring(0, Math.min(markdown.length(), 12000))
                .replaceAll("!\\[([^\\]]*)]\\([^)]*\\)", "$1")
                .replaceAll("\\[([^\\]]+)]\\([^)]*\\)", "$1")
                .replaceAll("(?m)^\\s{0,3}#{1,6}\\s*", "")
                .replaceAll("(?m)^\\s*[-*+]\\s+", "• ")
                .replaceAll("<[^>]*>", "")
                .replace("**", "").replace("__", "").replace("`", "")
                .replaceAll("\\n{3,}", "\n\n").trim();
        return notes.length() > 2400 ? notes.substring(0, 2400) + "…" : notes;
    }
}
