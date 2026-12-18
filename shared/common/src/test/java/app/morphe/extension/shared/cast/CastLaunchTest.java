/*
 * Copyright (C) 2026 lavin33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavin33, 2026-12-04
 * Written by lavin33, 2026-12-18
 */

package app.morphe.extension.shared.cast;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Test;

public class CastLaunchTest {
    @Test
    public void launchesTheDefaultMediaReceiverWithTheRequestId() throws Exception {
        JSONObject request = CastConnection.launchRequest(7);

        assertEquals("LAUNCH", request.getString("type"));
        assertEquals("CC1AD845", request.getString("appId"));
        assertEquals(7, request.getInt("requestId"));
        assertEquals(3, request.length());
    }

    @Test
    public void aSpeakerOfAPairRefusesTheLaunchAsNotAllowed() throws Exception {
        JSONObject error = new JSONObject().put("type", "LAUNCH_ERROR").put("reason", "NOT_ALLOWED");

        CastConnection.LaunchRejectedException rejected = CastConnection.launchRejection(error);

        assertNotNull(rejected);
        assertTrue(rejected.isNotAllowed());
        assertEquals("Launch failed: NOT_ALLOWED", rejected.getMessage());
    }

    @Test
    public void otherLaunchFailuresAreNotReportedAsNotAllowed() throws Exception {
        JSONObject error = new JSONObject().put("type", "LAUNCH_ERROR").put("reason", "NOT_FOUND");

        assertFalse(CastConnection.launchRejection(error).isNotAllowed());
    }

    @Test
    public void statusMessagesDuringTheLaunchAreNotFailures() throws Exception {
        assertNull(CastConnection.launchRejection(new JSONObject().put("type", "RECEIVER_STATUS")));
    }
}
