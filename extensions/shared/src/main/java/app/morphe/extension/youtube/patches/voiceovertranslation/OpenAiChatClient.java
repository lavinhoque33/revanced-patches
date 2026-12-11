/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Written by lavinhoque33, 2026-12-11
 *
 * See the included NOTICE file for GPLv3 §7(b) and §7(c) terms that apply to this code.
 */

package app.morphe.extension.youtube.patches.voiceovertranslation;

import androidx.annotation.Nullable;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.function.Consumer;

import app.morphe.extension.shared.requests.Requester;
import app.morphe.extension.youtube.settings.Settings;

/**
 * Chat completions calls to the custom OpenAI-compatible provider, shared by the voice over
 * translation and by the caption translation. Blocking: call it off the main thread.
 */
public final class OpenAiChatClient {

    private static final int CONNECT_TIMEOUT_MS = 10_000;

    /**
     * Some gateways sit behind a firewall that rejects a request without a browser style
     * User-Agent (Cloudflare answers HTTP 403 "error code: 1010").
     */
    private static final String USER_AGENT = "Mozilla/5.0 (Linux; Android) RVX-Patches";

    private OpenAiChatClient() {
    }

    /** A request that got no usable answer. */
    public static final class ChatException extends IOException {
        /** HTTP status of the answer, or 0 when there was none (no connection, bad response body). */
        public final int httpStatus;
        /** Error text of the server, empty if it sent none. The API key is already removed. */
        public final String detail;
        public final long retryAfterMs;

        ChatException(String message, int httpStatus, String detail, long retryAfterMs, @Nullable Throwable cause) {
            super(message, cause);
            this.httpStatus = httpStatus;
            this.detail = detail;
            this.retryAfterMs = retryAfterMs;
        }

        /** Unauthorized, forbidden and similar answers do not change by asking again. */
        public boolean isRetryable() {
            return httpStatus == 0 || httpStatus == 408 || httpStatus == 429 || httpStatus >= 500;
        }
    }

    /** The saved settings of the custom provider, known to be usable. */
    public static final class CustomConfig {
        final String endpointUrl;
        final String apiKey;
        final String model;

        private CustomConfig(String endpointUrl, String apiKey, String model) {
            this.endpointUrl = endpointUrl;
            this.apiKey = apiKey;
            this.model = model;
        }

        String hostForLog() {
            return OpenAiChatProtocol.hostForLog(endpointUrl);
        }
    }

    /**
     * @return the string key that names what is wrong with the custom provider settings, or null
     * when they are usable. The API key is optional for servers that need none.
     */
    @Nullable
    public static String customConfigProblem() {
        if (OpenAiChatProtocol.buildChatCompletionsUrl(Settings.GOOGLE_VOT_CUSTOM_BASE_URL.get()) == null) {
            return "morphe_vot_custom_base_url_invalid";
        }
        if (Settings.GOOGLE_VOT_CUSTOM_MODEL.get().trim().isEmpty()) return "morphe_vot_custom_model_missing";
        return null;
    }

    /** @return the saved custom provider settings; call only when {@link #customConfigProblem()} is null. */
    static CustomConfig readCustomConfig() {
        String endpointUrl = OpenAiChatProtocol.buildChatCompletionsUrl(Settings.GOOGLE_VOT_CUSTOM_BASE_URL.get());
        if (endpointUrl == null) throw new IllegalStateException("Custom base URL is not valid");

        return new CustomConfig(endpointUrl,
                Settings.GOOGLE_VOT_CUSTOM_API_KEY.get().trim(),
                Settings.GOOGLE_VOT_CUSTOM_MODEL.get().trim());
    }

    /**
     * Sends the request body and returns the connection with the request written, ready to read.
     * An empty API key sends no Authorization header, which local servers need.
     * Redirects are not followed: a gateway that redirects an https POST to http cannot be followed
     * safely, and the status code is a clearer error than the exception a followed redirect gives.
     */
    static HttpURLConnection openConnection(String url, String apiKey, byte[] body, int readTimeoutMs)
            throws IOException {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setRequestMethod("POST");
        conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
        conn.setReadTimeout(readTimeoutMs);
        conn.setInstanceFollowRedirects(false);
        conn.setRequestProperty("Content-Type", "application/json");
        conn.setRequestProperty("Accept", "application/json");
        conn.setRequestProperty("User-Agent", USER_AGENT);
        if (!apiKey.isEmpty()) conn.setRequestProperty("Authorization", "Bearer " + apiKey);
        conn.setRequestProperty("Accept-Encoding", "identity");
        // No streaming mode: a small body is buffered, and a rejected request (401) is then answered
        // with its status instead of an exception about retrying a streamed body.
        conn.setDoOutput(true);
        try (OutputStream os = conn.getOutputStream()) {
            os.write(body);
        }
        return conn;
    }

    /** The error body of a non-success answer. Android throws from getInputStream() for those. */
    static String readErrorBody(HttpURLConnection conn) {
        try (InputStream es = conn.getErrorStream()) {
            if (es == null) return "";

            StringBuilder body = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(es, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) body.append(line);
            }
            return body.toString();
        } catch (Exception ignored) {
            return "";
        }
    }

    /** Seconds the server asked to wait, as milliseconds. 0 when absent or not a number. */
    static long retryAfterMs(HttpURLConnection conn) {
        String header = conn.getHeaderField("Retry-After");
        if (header == null) return 0;
        try {
            return Math.max(0, Long.parseLong(header.trim())) * 1000;
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    /**
     * Translates lines with the custom provider in one non-streamed request.
     *
     * @param onConnection called with the open connection so the caller can disconnect it to cancel.
     * @return one entry per line, null where the model returned nothing usable for it.
     * @throws ChatException if the provider could not be reached or did not answer with a translation.
     */
    public static List<String> translateLines(List<String> lines, String targetLang, int readTimeoutMs,
                                              Consumer<HttpURLConnection> onConnection) throws ChatException {
        CustomConfig config = readCustomConfig();
        try {
            JSONObject body = OpenAiChatProtocol.buildCustomBody(config.model, lines, targetLang);
            HttpURLConnection conn = openConnection(config.endpointUrl, config.apiKey,
                    body.toString().getBytes(StandardCharsets.UTF_8), readTimeoutMs);
            onConnection.accept(conn);
            try {
                return readTranslatedLines(conn, config, lines.size());
            } finally {
                conn.disconnect();
            }
        } catch (ChatException ex) {
            throw ex;
        } catch (IOException | JSONException ex) {
            String reason = OpenAiChatProtocol.describeFailure(ex, config.apiKey, 150);
            throw new ChatException("Custom request failed: " + reason, 0, reason, 0, ex);
        }
    }

    private static List<String> readTranslatedLines(HttpURLConnection conn, CustomConfig config, int lineCount)
            throws IOException, JSONException {
        final int code = conn.getResponseCode();
        if (code != HttpURLConnection.HTTP_OK) {
            String detail = OpenAiChatProtocol.redactKey(
                    OpenAiChatProtocol.parseErrorMessage(readErrorBody(conn)), config.apiKey);
            throw new ChatException("Custom HTTP status: " + code + (detail.isEmpty() ? "" : " " + detail),
                    code, detail, retryAfterMs(conn), null);
        }

        String content = OpenAiChatProtocol.parseMessageContent(Requester.parseString(conn));
        return OpenAiChatProtocol.parseNumberedOutput(content, lineCount);
    }
}
