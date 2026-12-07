/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04
 */

package app.morphe.extension.shared.patches;

import static org.junit.Assert.*;

import org.junit.Test;

import java.io.IOException;
import java.io.StringReader;
import java.util.Arrays;
import java.util.stream.Collectors;

public class PatchesUpdateDataTest {
    private static String release(String version, boolean prerelease) {
        return release(version, prerelease, "https://example.com/rvx-lavin.reseam");
    }

    private static String release(String version, boolean prerelease, String url) {
        return "{\"version\":\"" + version.replace("\n", "\\n")
                + "\",\"prerelease\":" + prerelease + ",\"download_url\":\"" + url
                + "\",\"patches\":[{\"compatible_packages\":[{}]}]}";
    }

    private static String select(String installed, String channel, String... entries) {
        String index = Arrays.stream(entries).collect(Collectors.joining(",", "{\"releases\":[", "]}"));
        try {
            var selected = PatchesUpdateData.selectRelease(installed, channel, new StringReader(index));
            return selected == null ? null : selected.version;
        } catch (IOException exception) {
            throw new AssertionError(exception);
        }
    }

    private static String selectVersion(String installed, String channel, String stable, String development) {
        return select(installed, channel, release(stable, false), release(development, true));
    }

    @Test
    public void semanticPrereleaseOrder() {
        String[] versions = {"1.0.0-alpha", "1.0.0-alpha.1", "1.0.0-alpha.beta", "1.0.0-beta",
                "1.0.0-beta.2", "1.0.0-beta.11", "1.0.0-rc.1", "1.0.0"};
        for (int index = 1; index < versions.length; index++) {
            assertTrue(PatchesUpdateData.compareVersions(versions[index - 1], versions[index]) < 0);
            assertTrue(PatchesUpdateData.compareVersions(versions[index], versions[index - 1]) > 0);
        }
    }

    @Test
    public void developmentStableAndNextDevelopmentOrder() {
        assertTrue(PatchesUpdateData.compareVersions("1.34.2-dev.2", "1.34.2-dev.10") < 0);
        assertTrue(PatchesUpdateData.compareVersions("1.34.2-dev.2", "1.34.2") < 0);
        assertTrue(PatchesUpdateData.compareVersions("1.34.2", "1.34.3-dev.1") < 0);
        assertTrue(PatchesUpdateData.compareVersions("2.0.0", "1.99.99") > 0);
    }

    @Test
    public void metadataDoesNotChangePrecedence() {
        assertEquals(Integer.valueOf(0), PatchesUpdateData.compareVersions("1.2.3+build.1", "1.2.3+other"));
        assertEquals(Integer.valueOf(0), PatchesUpdateData.compareVersions("1.2.3-dev.2+x", "1.2.3-dev.2"));
    }

    @Test
    public void malformedVersionsCannotProduceNotice() {
        String[] invalid = {"Unknown", "", "v1.2.3", "1.2", "1.02.3", "1.2.3-dev.01", "1.2.3-",
                "1.2.3-hello..world", "1.2.3+", "1.2.3\n", "-1.2.3", "1.2.3-ç"};
        for (String version : invalid) {
            assertNull(version, PatchesUpdateData.compareVersions(version, "1.2.3"));
            assertNull(version, selectVersion(version, "DEV", "2.0.0", "2.1.0-dev.1"));
            assertNull(version, selectVersion("1.0.0", "STABLE", version, "2.1.0-dev.1"));
        }
        assertNull(PatchesUpdateData.compareVersions(null, "1.0.0"));
    }

    @Test
    public void arbitrarilyLargeNumericIdentifiersDoNotOverflow() {
        assertTrue(PatchesUpdateData.compareVersions("999999999999999999999.0.0", "2.0.0") > 0);
        assertTrue(PatchesUpdateData.compareVersions("1.0.0-dev.999999999999999999999", "1.0.0-dev.9") > 0);
    }

    @Test
    public void installedChannelDefault() {
        assertEquals("DEV", PatchesUpdateData.defaultChannel("1.34.2-dev.2"));
        assertEquals("DEV", PatchesUpdateData.defaultChannel("1.62.0-reseam-preview.1"));
        assertEquals("STABLE", PatchesUpdateData.defaultChannel("1.34.2+build-with-dashes"));
        assertEquals("STABLE", PatchesUpdateData.defaultChannel("1.34.2"));
        assertEquals("STABLE", PatchesUpdateData.defaultChannel("Unknown"));
    }

    @Test
    public void stableChannelExcludesDevelopment() {
        assertEquals("1.34.2", selectVersion("1.34.1", "STABLE", "1.34.2", "1.35.0-dev.1"));
        assertNull(selectVersion("1.34.1", "STABLE", "1.35.0-dev.1", "1.35.0-dev.2"));
    }

    @Test
    public void developmentChannelChoosesNewestAcrossUnsortedReleases() {
        assertEquals("1.34.3", selectVersion("1.34.2-dev.1", "DEV", "1.34.3", "1.34.2-dev.2"));
        assertEquals("1.34.2", selectVersion("1.34.2-dev.1", "DEV", "1.34.2", "1.34.2-dev.2"));
        assertEquals("1.34.3-dev.1", selectVersion("1.34.2", "DEV", "1.34.2", "1.34.3-dev.1"));
        assertEquals("1.34.2-dev.2",
                selectVersion("1.34.2-dev.1", "DEV", "invalid", "1.34.2-dev.2"));
    }

    @Test
    public void offEqualOlderAndUnknownNeverOfferUpdate() {
        assertNull(selectVersion("1.34.2", "OFF", "2.0.0", "3.0.0-dev.1"));
        assertNull(selectVersion("1.34.2", "garbage", "2.0.0", "3.0.0-dev.1"));
        assertNull(selectVersion("1.34.2", "DEV", "1.34.2", "1.34.2-dev.2"));
        assertNull(selectVersion("1.34.2", "DEV", "1.34.1", "Unknown"));
    }

    @Test
    public void stableHonorsIndexFlagAndOnlyOffersBundleEntries() {
        assertEquals("1.63.0", select("1.62.0-reseam-preview.1", "STABLE",
                release("1.64.0", true), release("1.70.0", false, "https://example.com/fake.apk"),
                release("1.62.0", false), release("1.63.0", false), release("1.63.0-reseam-preview.9", true)));
        assertEquals("1.63.0-reseam-preview.10", select("1.62.0-reseam-preview.1", "DEV",
                release("1.63.0-reseam-preview.10", true), release("1.63.0-reseam-preview.9", true),
                release("1.62.0", false)));
    }

    @Test
    public void notesAreReadablePlainTextAndBounded() {
        assertEquals("Features\n• Fix: Read more",
                PatchesUpdateData.releaseNotes("## Features\n* **Fix:** [Read more](https://example.com)"));
        assertEquals("safe", PatchesUpdateData.releaseNotes("<b>safe</b>"));
        assertTrue(PatchesUpdateData.releaseNotes("a".repeat(20000)).length() <= 2401);
        assertEquals("", PatchesUpdateData.releaseNotes(""));
    }
}
