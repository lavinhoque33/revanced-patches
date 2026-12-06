/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-04.
 * Modified by lavinhoque33, 2026-12-05.
 * Modified by lavinhoque33, 2026-11-15.
 * Written by lavinhoque33, 2026-11-15.
 */
package app.morphe.extension.music.patches.smartshuffle;

import com.google.protobuf.CodedInputStream;
import com.google.protobuf.CodedOutputStream;
import com.google.protobuf.MessageLite;

import java.io.IOException;
import java.util.function.Consumer;

import app.morphe.extension.music.settings.MusicSettingsStrings;
import app.morphe.extension.shared.utils.Utils;
import app.reseam.runtime.Export;

/**
 * Correlates the native playlist picker's real server response, never its command dispatch, with Keep. The picker
 * saves into an existing playlist through an edit request and into a new one through a create-playlist request.
 */
public final class SmartShuffleKeep {
    public interface Request {
        byte[] rvxKeepRequest();
    }

    /** The create-playlist request: serializes the same state the native builder would send. */
    public interface CreateRequest {
        byte[] rvxKeepCreateRequest();
    }

    /** Marks the one native response class that answers the create-playlist request; no other message is a result. */
    public interface CreateResponse {
    }

    private static final int ADD_TO_PLAYLIST = 69487224;
    private static final int VIDEO_ADDED_RESULT = 138418859;
    private static final int CREATE_VIDEO_ID = 3 << 3 | 2;
    private static final int CREATE_SOURCE_PLAYLIST = 6 << 3 | 2;
    private static final int CREATE_PLAYLIST_ID = 2;
    private static final int MIN_PLAYLIST_ID_BYTES = 11;
    private static final int MAX_PLAYLIST_ID_BYTES = 64;
    private static final int MAX_PROTO_BYTES = 1024 * 1024;
    private static Pending pending;

    private static final class Pending {
        final String videoId;
        final long occurrenceId;
        final Consumer<Boolean> confirmed;
        boolean dispatched;
        boolean confirmationDumped;
        Object request;
        Object createRequest;
        String destination;

        Pending(String videoId, long occurrenceId, Consumer<Boolean> confirmed) {
            this.videoId = videoId;
            this.occurrenceId = occurrenceId;
            this.confirmed = confirmed;
        }

        /** Whether a native edit or create request already carries this Keep; call while holding the class lock. */
        boolean owned() {
            return request != null || createRequest != null;
        }
    }

    record Edit(String playlistId, String videoId) {}

    private SmartShuffleKeep() {}

    static void pick(String videoId, long occurrenceId, Consumer<Boolean> confirmed) {
        Pending selection = new Pending(videoId, occurrenceId, confirmed);
        Pending previous;
        synchronized (SmartShuffleKeep.class) {
            previous = pending;
            pending = selection;
        }
        log(selection, "picker-request replacing=" + (previous != null));
        if (previous != null) previous.confirmed.accept(false);

        Utils.runOnMainThread(() -> {
            synchronized (SmartShuffleKeep.class) {
                if (pending != selection) return;
            }
            try {
                SmartShuffleNative.dispatch(pickerCommand(videoId), () -> {
                    synchronized (SmartShuffleKeep.class) {
                        if (pending != selection) return false;
                        selection.dispatched = true;
                        return true;
                    }
                }, exception -> unavailable(selection, "command-dispatch-failed"));
            } catch (Exception exception) {
                unavailable(selection, "command-dispatch-failed");
            }
        });
    }

    /** Native ilj's client-built field-1 endpoint; the r3 construction was unchanged in r4. */
    static byte[] pickerCommand(String videoId) throws IOException {
        int payloadSize = CodedOutputStream.computeStringSize(1, videoId);
        byte[] bytes = new byte[CodedOutputStream.computeTagSize(ADD_TO_PLAYLIST)
                + CodedOutputStream.computeUInt32SizeNoTag(payloadSize) + payloadSize];
        CodedOutputStream output = CodedOutputStream.newInstance(bytes);
        output.writeTag(ADD_TO_PLAYLIST, 2);
        output.writeUInt32NoTag(payloadSize);
        output.writeString(1, videoId);
        output.checkNoSpaceLeft();
        return bytes;
    }

    public static void cancelPending() {
        Pending selection;
        synchronized (SmartShuffleKeep.class) {
            selection = pending;
            pending = null;
        }
        if (selection != null) {
            log(selection, "cancelled");
            selection.confirmed.accept(false);
        }
    }

    /** Receives the fully built native edit request, not an optimistic selection or a request builder. */
    @Export
    public static void onEditStarted(Object request) {
        Pending selection = currentPending();
        if (selection == null) return;

        try {
            synchronized (SmartShuffleKeep.class) {
                if (pending != selection || !selection.dispatched) return;
                if (selection.owned()) {
                    reject(selection, "request-already-owned");
                    return;
                }
            }

            byte[] bytes = request instanceof Request nativeRequest ? nativeRequest.rvxKeepRequest() : null;
            Edit edit = matchingEdit(selection, request, bytes);
            if (edit == null) return;

            synchronized (SmartShuffleKeep.class) {
                if (pending != selection || !selection.dispatched || selection.owned()) {
                    reject(selection, "request-owner-changed");
                    return;
                }
                selection.request = request;
                selection.destination = edit.playlistId;
            }
            log(selection, "edit-started");
        } catch (Exception exception) {
            reject(selection, "request-parse-failed");
        }
    }

    /** The success callback still carries the genuine request before native code reuses its parameter. */
    @Export
    public static void onEditCompleted(Object request, Object response) {
        Pending selection = currentPending();
        if (selection == null) return;

        String rejection;
        synchronized (SmartShuffleKeep.class) {
            if (pending != selection) return;
            rejection = !selection.dispatched ? "response-before-dispatch"
                    : selection.request == null || selection.destination == null ? "request-not-owned"
                    : selection.request != request ? "request-identity-mismatch" : null;
        }
        if (rejection != null) {
            rejectCompletion(selection, rejection, request, response, null, null);
            return;
        }

        byte[] requestBytes = null;
        byte[] responseBytes = null;
        try {
            requestBytes = request instanceof Request nativeRequest ? nativeRequest.rvxKeepRequest() : null;
            Edit edit = matchingEdit(selection, request, requestBytes);
            if (edit == null) {
                rejectCompletion(selection, "request-mismatch", request, response, requestBytes, null);
                return;
            }
            if (!(response instanceof MessageLite message)) {
                rejectCompletion(selection, "response-not-protobuf", request, response, requestBytes, null);
                return;
            }
            responseBytes = message.toByteArray();
            boolean edited = confirmedEdit(responseBytes, edit.videoId, edit.playlistId);
            synchronized (SmartShuffleKeep.class) {
                if (pending != selection || !selection.dispatched) return;
                rejection = selection.request != request ? "request-identity-mismatch"
                        : !edit.playlistId.equals(selection.destination) ? "request-destination-mismatch"
                        : !edited ? "response-not-confirmed-add" : null;
                if (rejection == null) pending = null;
            }
            if (rejection != null) {
                rejectCompletion(selection, rejection, request, response, requestBytes, responseBytes);
                return;
            }
            log(selection, "result confirmed=true");
            selection.confirmed.accept(true);
        } catch (Exception exception) {
            rejectCompletion(selection, "response-parse-failed", request, response, requestBytes, responseBytes);
        }
    }

    /** Receives the fully built native create-playlist request just before it leaves for the network. */
    @Export
    public static void onCreateStarted(Object request) {
        Pending selection = currentPending();
        if (selection == null) return;

        try {
            synchronized (SmartShuffleKeep.class) {
                if (pending != selection || !selection.dispatched) return;
                if (selection.owned()) {
                    reject(selection, "request-already-owned");
                    return;
                }
            }

            byte[] bytes = ((CreateRequest) request).rvxKeepCreateRequest();
            if (!selection.videoId.equals(createdVideo(bytes))) {
                reject(selection, "create-request-not-single-picked-video");
                return;
            }

            synchronized (SmartShuffleKeep.class) {
                if (pending != selection || !selection.dispatched || selection.owned()) {
                    reject(selection, "request-owner-changed");
                    return;
                }
                selection.createRequest = request;
            }
            log(selection, "create-started");
        } catch (Exception exception) {
            reject(selection, "create-request-parse-failed");
        }
    }

    /**
     * The parsed server response reaches native code together with the exact request it answers. Every other
     * response through this hook, and every response after cancellation or replacement, is ignored silently.
     *
     * <p>A create is confirmed only when the native response class carries exactly one playlist id: a single
     * length-delimited field 2 holding an id-shaped token. That is what the server returns once the playlist exists.
     */
    @Export
    public static void onCreateCompleted(Object request, Object response) {
        Pending selection = ownerOfCreate(request);
        if (selection == null) return;

        String rejection = createRejection(selection, request, response);
        if (rejection != null) {
            reject(selection, rejection);
            return;
        }

        synchronized (SmartShuffleKeep.class) {
            if (pending != selection || !selection.dispatched || selection.createRequest != request) return;

            pending = null;
        }
        log(selection, "result confirmed=true path=create");
        selection.confirmed.accept(true);
    }

    private static String createRejection(Pending selection, Object request, Object response) {
        try {
            byte[] requestBytes = ((CreateRequest) request).rvxKeepCreateRequest();
            if (!selection.videoId.equals(createdVideo(requestBytes))) return "create-request-mismatch";
            if (!(response instanceof CreateResponse) || !(response instanceof MessageLite message)) {
                return "create-response-wrong-type";
            }

            return createdPlaylistRejection(message.toByteArray());
        } catch (Exception exception) {
            return "create-response-parse-failed";
        }
    }

    private static synchronized Pending ownerOfCreate(Object request) {
        Pending selection = pending;
        return selection != null && selection.dispatched && request != null && selection.createRequest == request
                ? selection : null;
    }

    private static Edit matchingEdit(Pending selection, Object request, byte[] bytes) throws IOException {
        if (!(request instanceof Request)) {
            reject(selection, "request-not-native-wrapper");
            return null;
        }
        Edit edit = bytes == null ? null : readEdit(bytes);
        if (edit == null) {
            reject(selection, "request-not-single-add-with-destination");
            return null;
        }
        if (!selection.videoId.equals(edit.videoId)) {
            reject(selection, "request-video-mismatch");
            return null;
        }
        return edit;
    }

    private static void rejectCompletion(Pending selection, String reason, Object request, Object response,
                                         byte[] requestBytes, byte[] responseBytes) {
        reject(selection, reason);
        synchronized (SmartShuffleKeep.class) {
            if (pending != selection || selection.confirmationDumped) return;
            selection.confirmationDumped = true;
        }
        SmartShuffleKeepDiagnostics.dump(selection.occurrenceId, selection.videoId, selection.destination,
                reason, request, response, requestBytes, responseBytes);
    }

    private static synchronized Pending currentPending() {
        return pending;
    }

    private static void log(Pending selection, String lifecycle) {
        SmartShuffleManager.debug(() -> "Smart Shuffle Keep picker occurrence=" + selection.occurrenceId
                + " video=" + SmartShuffleManager.logId(selection.videoId) + " " + lifecycle);
    }

    private static void reject(Pending selection, String reason) {
        log(selection, "rejected=" + reason);
    }

    private static void unavailable(Pending selection, String reason) {
        synchronized (SmartShuffleKeep.class) {
            if (pending != selection) return;
        }

        Utils.runOnMainThreadNowOrLater(() -> {
            synchronized (SmartShuffleKeep.class) {
                if (pending != selection) return;

                pending = null;
                reject(selection, reason);
                Utils.showToastShort(MusicSettingsStrings.INSTANCE.getMorpheSmartShuffleKeepUnavailable());
            }
            selection.confirmed.accept(false);
        });
    }


    static Edit readEdit(byte[] bytes) throws IOException {
        if (bytes.length > MAX_PROTO_BYTES) return null;

        CodedInputStream input = CodedInputStream.newInstance(bytes);
        String playlistId = "";
        String videoId = "";
        int destinations = 0;
        int actions = 0;
        for (int tag; (tag = input.readTag()) != 0;) {
            if (tag == (3 << 3 | 2)) {
                playlistId = input.readStringRequireUtf8();
                destinations++;
            } else if (tag == (2 << 3 | 2)) {
                videoId = addedVideo(input.readByteArray());
                actions++;
            } else {
                skip(input, tag);
            }
        }
        return destinations == 1 && !playlistId.isEmpty() && actions == 1 && !videoId.isEmpty()
                ? new Edit(playlistId, videoId) : null;
    }

    /** The one picked video of a create-playlist request, or empty unless it is exactly that and nothing else. */
    static String createdVideo(byte[] bytes) throws IOException {
        if (bytes == null || bytes.length > MAX_PROTO_BYTES) return "";

        CodedInputStream input = CodedInputStream.newInstance(bytes);
        String videoId = "";
        int videos = 0;
        int sources = 0;
        for (int tag; (tag = input.readTag()) != 0;) {
            if (tag == CREATE_VIDEO_ID) {
                videoId = input.readStringRequireUtf8();
                videos++;
            } else {
                if (tag == CREATE_SOURCE_PLAYLIST) sources++;
                skip(input, tag);
            }
        }
        return videos == 1 && sources == 0 ? videoId : "";
    }

    /**
     * Why a create response does not carry exactly one playlist id, or null when it does. Everything else in the
     * message is skipped, but it must still parse to the end.
     */
    static String createdPlaylistRejection(byte[] bytes) throws IOException {
        if (bytes.length > MAX_PROTO_BYTES) return "create-response-oversized";

        CodedInputStream input = CodedInputStream.newInstance(bytes);
        int ids = 0;
        boolean validId = false;
        for (int tag; (tag = input.readTag()) != 0;) {
            if (tag >>> 3 != CREATE_PLAYLIST_ID) {
                skip(input, tag);
                continue;
            }

            ids++;
            boolean lengthDelimited = (tag & 7) == 2;
            validId = lengthDelimited && playlistIdShaped(input.readByteArray());
            if (!lengthDelimited) skip(input, tag);
        }
        return ids == 0 ? "create-response-playlist-id-missing"
                : ids > 1 ? "create-response-playlist-id-duplicate"
                : validId ? null : "create-response-playlist-id-invalid";
    }

    /** Whether bytes are a playlist id's shape, a short URL-safe token; never a claim about the id itself. */
    private static boolean playlistIdShaped(byte[] id) {
        if (id.length < MIN_PLAYLIST_ID_BYTES || id.length > MAX_PLAYLIST_ID_BYTES) return false;

        for (byte value : id) {
            boolean token = value >= '0' && value <= '9' || value >= 'A' && value <= 'Z'
                    || value >= 'a' && value <= 'z' || value == '_' || value == '-';
            if (!token) return false;
        }
        return true;
    }

    private static String addedVideo(byte[] bytes) throws IOException {
        CodedInputStream input = CodedInputStream.newInstance(bytes);
        int action = 0;
        int actions = 0;
        int videos = 0;
        String videoId = "";
        for (int tag; (tag = input.readTag()) != 0;) {
            if (tag == (6 << 3)) {
                action = input.readInt32();
                actions++;
            } else if (tag == (2 << 3 | 2)) {
                videoId = input.readStringRequireUtf8();
                videos++;
            } else {
                skip(input, tag);
            }
        }
        return action == 1 && actions == 1 && videos == 1 ? videoId : "";
    }

    static boolean confirmedEdit(byte[] bytes, String videoId, String playlistId) throws IOException {
        if (bytes.length > MAX_PROTO_BYTES) return false;

        CodedInputStream input = CodedInputStream.newInstance(bytes);
        int status = 0;
        int statuses = 0;
        int results = 0;
        int destinations = 0;
        boolean added = false;
        boolean destinationMatches = true;
        for (int tag; (tag = input.readTag()) != 0;) {
            if (tag == (2 << 3)) {
                status = input.readInt32();
                statuses++;
            } else if (tag == (12 << 3 | 2)) {
                results++;
                added = addedResult(input.readByteArray(), videoId);
            } else if (tag == (20 << 3 | 2)) {
                // Native response destination override; otherwise native uses the request's destination.
                destinations++;
                destinationMatches = playlistId.equals(input.readStringRequireUtf8());
            } else {
                skip(input, tag);
            }
        }
        return statuses == 1 && status == 1 && results == 1 && added
                && destinations <= 1 && destinationMatches;
    }

    private static boolean addedResult(byte[] bytes, String videoId) throws IOException {
        CodedInputStream input = CodedInputStream.newInstance(bytes);
        int results = 0;
        boolean added = false;
        for (int tag; (tag = input.readTag()) != 0;) {
            if (tag == (VIDEO_ADDED_RESULT << 3 | 2)) {
                results++;
                added = addedIdentity(input.readByteArray(), videoId);
            } else {
                skip(input, tag);
            }
        }
        return results == 1 && added;
    }

    private static boolean addedIdentity(byte[] bytes, String videoId) throws IOException {
        CodedInputStream input = CodedInputStream.newInstance(bytes);
        String addedVideo = "";
        String setVideoId = "";
        int videos = 0;
        int entries = 0;
        for (int tag; (tag = input.readTag()) != 0;) {
            if (tag == (1 << 3 | 2)) {
                addedVideo = input.readStringRequireUtf8();
                videos++;
            } else if (tag == (2 << 3 | 2)) {
                setVideoId = input.readStringRequireUtf8();
                entries++;
            } else {
                skip(input, tag);
            }
        }
        return videos == 1 && entries == 1 && videoId.equals(addedVideo) && !setVideoId.isEmpty();
    }

    private static void skip(CodedInputStream input, int tag) throws IOException {
        int wire = tag & 7;
        if (wire == 3 || wire == 4 || !input.skipField(tag)) {
            throw new IOException("Unexpected protobuf group");
        }
    }
}
