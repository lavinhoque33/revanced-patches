/*
 * Copyright 2026 anddea contributors.
 * Adapted from https://github.com/anddea/revanced-patches/pull/1957.
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavin33, 2026-12-04.
 */

package app.morphe.extension.shared.requests;

import java.io.ByteArrayOutputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.CookieHandler;
import java.net.HttpURLConnection;
import java.net.ProtocolException;
import java.net.Proxy;
import java.net.ProxySelector;
import java.net.URI;
import java.net.URL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.TimeUnit;

import okhttp3.Call;
import okhttp3.ConnectionSpec;
import okhttp3.Headers;
import okhttp3.HttpUrl;
import okhttp3.Interceptor;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okio.BufferedSink;

/**
 * An {@link HttpURLConnection} that sends its request with OkHttp.
 * <p>
 * The connection of the platform tries the addresses of a host one after the other, each for the whole
 * connect timeout, and the IPv6 addresses come first. On a network that drops IPv6 traffic without an error,
 * a request then times out before any IPv4 address is tried. OkHttp tries IPv6 and IPv4 addresses
 * at the same time and uses the first that connects (RFC 8305).
 * <p>
 * Races TCP routes, not HTTP requests: a request is never sent twice. Response bodies are streamed;
 * extension request bodies are small and kept in memory until the request is sent.
 * The client is set up as the platform sets up its own: HTTP/1.1 only, the cipher suites and TLS versions
 * of the socket, the system proxy and cookie handler, and no redirects between http and https.
 * Redirects that could forward private headers across origins, or replay a body, are blocked.
 * {@link #disconnect()} cancels the request at any point, also before it is sent.
 */
public final class OkHttpURLConnection extends HttpURLConnection {
    private static final Set<String> METHODS = Set.of(
            "OPTIONS", "GET", "HEAD", "POST", "PUT", "DELETE", "TRACE", "PATCH");
    private static final Set<String> BODY_METHODS = Set.of("POST", "PUT", "PATCH", "DELETE");
    private static final Set<String> PUBLIC_HEADERS = Set.of(
            "accept", "accept-encoding", "accept-language", "range", "user-agent");

    private static final class ClientHolder {
        static final OkHttpClient CLIENT = new OkHttpClient.Builder()
                .fastFallback(true)
                .retryOnConnectionFailure(false)
                .followSslRedirects(false)
                .protocols(Collections.singletonList(Protocol.HTTP_1_1))
                .connectionSpecs(Arrays.asList(
                        new ConnectionSpec.Builder(ConnectionSpec.MODERN_TLS)
                                .allEnabledCipherSuites()
                                .allEnabledTlsVersions()
                                .build(),
                        ConnectionSpec.CLEARTEXT))
                .writeTimeout(0, TimeUnit.MILLISECONDS)
                .addNetworkInterceptor(OkHttpURLConnection::exchange)
                .build();
    }

    private final OkHttpClient baseClient;
    private final Headers.Builder requestHeaders = new Headers.Builder();
    private BufferedBody requestBody;
    private volatile Call call;
    private volatile Response response;
    /** The thread that sent the request, which is the one that reads the response. */
    private volatile Thread requester;
    private volatile boolean disconnected;
    private IOException failure;

    public OkHttpURLConnection(URL url) {
        this(url, ClientHolder.CLIENT);
    }

    /**
     * @param client Client to send the request with, built from {@link #newClientBuilder()}.
     */
    OkHttpURLConnection(URL url, OkHttpClient client) {
        super(url);
        baseClient = client;
    }

    /** A client with the exchange rules of the default one, for a caller that changes its routes. */
    static OkHttpClient.Builder newClientBuilder() {
        return ClientHolder.CLIENT.newBuilder();
    }

    @Override
    public void connect() throws IOException {
        // A request that can carry a body may still be written after connect(), as on Android: do not send it yet.
        if (doOutput || BODY_METHODS.contains(method)) connected = true;
        else execute();
    }

    @Override
    public void disconnect() {
        disconnected = true;
        Call sent = call;
        if (sent != null) sent.cancel();
        Response received = response;
        // Closing a response reads the rest of its body on the calling thread. Another thread may be inside a read
        // of the same body, and the timeouts of a socket allow one reader at a time, so only the thread that reads
        // the response closes it. The cancelled call has closed the socket either way, and the reader gets an
        // IOException.
        if (received != null && Thread.currentThread() == requester) received.close();
    }

    @Override
    public boolean usingProxy() {
        Response received = response;
        ExchangePolicy policy = received == null ? null : received.request().tag(ExchangePolicy.class);
        if (policy != null) return policy.usingProxy;
        Proxy proxy = baseClient.proxy();
        return proxy != null && proxy.type() != Proxy.Type.DIRECT;
    }

    @Override
    public void setRequestMethod(String method) throws ProtocolException {
        if (connected) throw new ProtocolException("Cannot change request method after connecting");
        if (!METHODS.contains(method)) throw new ProtocolException("Unsupported HTTP method: " + method);
        this.method = method;
    }

    @Override
    public void setIfModifiedSince(long time) {
        super.setIfModifiedSince(time);
        if (time == 0) requestHeaders.removeAll("If-Modified-Since");
        else requestHeaders.set("If-Modified-Since", new Date(time));
    }

    @Override
    public void setRequestProperty(String name, String value) {
        checkNotConnected();
        Objects.requireNonNull(name);
        // A header without a value is not sent, as with the connection of the platform.
        if (value != null) requestHeaders.set(name, value);
    }

    @Override
    public void addRequestProperty(String name, String value) {
        checkNotConnected();
        Objects.requireNonNull(name);
        if (value != null) requestHeaders.add(name, value);
    }

    @Override
    public String getRequestProperty(String name) {
        return name == null ? null : requestHeaders.get(name);
    }

    @Override
    public Map<String, List<String>> getRequestProperties() {
        checkNotConnected();
        return headerMap(requestHeaders.build(), null);
    }

    private void checkNotConnected() {
        if (connected) throw new IllegalStateException("Already connected");
    }

    @Override
    public OutputStream getOutputStream() throws IOException {
        if (call != null || failure != null) {
            throw new ProtocolException("cannot write request body after response has been read");
        }
        // As on Android, output switches a GET to POST, and a method with a body accepts one without output.
        if (doOutput && "GET".equals(method)) method = "POST";
        if (!BODY_METHODS.contains(method)) {
            throw new ProtocolException("method does not support a request body: " + method);
        }
        connected = true;
        if (requestBody == null) requestBody = new BufferedBody();
        return requestBody;
    }

    @Override
    public InputStream getInputStream() throws IOException {
        if (!doInput) throw new ProtocolException("Input is disabled");
        Response received = execute();
        if (received.code() == HTTP_NOT_FOUND || received.code() == HTTP_GONE) {
            throw new FileNotFoundException(url.toString());
        }
        if (received.code() >= HTTP_BAD_REQUEST) {
            throw new IOException("HTTP " + received.code() + " for " + url);
        }
        return received.body().byteStream();
    }

    @Override
    public InputStream getErrorStream() {
        Response received = response;
        return received != null && received.code() >= HTTP_BAD_REQUEST
                && !"HEAD".equals(method) && received.body().contentLength() != 0
                ? received.body().byteStream() : null;
    }

    @Override
    public int getResponseCode() throws IOException {
        return execute().code();
    }

    @Override
    public String getResponseMessage() throws IOException {
        return execute().message();
    }

    @Override
    public String getHeaderField(String name) {
        try {
            Response received = execute();
            return name == null ? statusLine(received) : received.header(name);
        } catch (IOException ignored) {
            return null;
        }
    }

    @Override
    public String getHeaderField(int index) {
        try {
            Response received = execute();
            if (index == 0) return statusLine(received);
            return index > 0 && index <= received.headers().size() ? received.headers().value(index - 1) : null;
        } catch (IOException ignored) {
            return null;
        }
    }

    @Override
    public String getHeaderFieldKey(int index) {
        try {
            Headers headers = execute().headers();
            return index > 0 && index <= headers.size() ? headers.name(index - 1) : null;
        } catch (IOException ignored) {
            return null;
        }
    }

    @Override
    public Map<String, List<String>> getHeaderFields() {
        try {
            Response received = execute();
            return headerMap(received.headers(), statusLine(received));
        } catch (IOException ignored) {
            return Collections.emptyMap();
        }
    }

    /**
     * Sends the request, if it is not sent yet, and waits for the response headers.
     */
    private synchronized Response execute() throws IOException {
        if (response != null) return response;
        if (failure != null) throw failure;
        if (disconnected) throw new IOException("HTTP request was disconnected");

        connected = true;
        try {
            Request request = buildRequest();
            OkHttpClient.Builder builder = baseClient.newBuilder()
                    .connectTimeout(getConnectTimeout(), TimeUnit.MILLISECONDS)
                    .readTimeout(getReadTimeout(), TimeUnit.MILLISECONDS)
                    .followRedirects(getInstanceFollowRedirects());
            if (baseClient == ClientHolder.CLIENT) {
                // Android can replace the system selector when PAC or network proxy settings change.
                ProxySelector selector = ProxySelector.getDefault();
                if (selector == null) builder.proxy(Proxy.NO_PROXY);
                else builder.proxySelector(selector);
            }
            Call sending = builder.build().newCall(request);
            call = sending;
            requester = Thread.currentThread();
            // The call and disconnect flag are both published before reading the other.
            if (disconnected) sending.cancel();
            Response received = sending.execute();
            response = received;
            if (disconnected) {
                received.close();
                throw new IOException("HTTP request was disconnected");
            }
            // After a redirect, the address is the one that gave the response.
            url = received.request().url().url();
            return received;
        } catch (IOException ex) {
            failure = ex;
            throw ex;
        }
    }

    private Request buildRequest() throws IOException {
        if (doOutput && "GET".equals(method)) method = "POST";
        if (doOutput && !BODY_METHODS.contains(method)) {
            throw new ProtocolException(method + " does not support output");
        }

        // With a length set by the caller, the platform sends the length after the headers of the caller.
        // Otherwise it sends the length of the body it kept, as the last header.
        long fixedLength = fixedContentLengthLong >= 0 ? fixedContentLengthLong : fixedContentLength;
        requestHeaders.removeAll("Content-Length");
        int lengthPosition = fixedLength >= 0 && BODY_METHODS.contains(method)
                ? requestHeaders.build().size() : Integer.MAX_VALUE;
        RequestBody body = null;
        if (BODY_METHODS.contains(method)) {
            BufferedBody bytes = requestBody == null ? new BufferedBody() : requestBody;
            if (fixedLength >= 0 && fixedLength != bytes.size()) {
                throw new ProtocolException("Expected " + fixedLength + " request bytes but received "
                        + bytes.size());
            }
            body = bytes.asRequestBody(chunkLength > 0);
            // The platform names a content type for these methods, if the caller did not.
            if (requestHeaders.get("Content-Type") == null && (doOutput || !"DELETE".equals(method))) {
                requestHeaders.set("Content-Type", "application/x-www-form-urlencoded");
            }
        }
        if (requestHeaders.get("User-Agent") == null) {
            String agent = System.getProperty("http.agent");
            if (agent != null) requestHeaders.set("User-Agent", agent);
        }

        Headers headers = requestHeaders.build();
        boolean publicRead = ("GET".equals(method) || "HEAD".equals(method)) && publicHeadersOnly(headers);
        ExchangePolicy policy = new ExchangePolicy(getInstanceFollowRedirects(), publicRead, lengthPosition);
        try {
            return new Request.Builder().url(url).headers(headers).method(method, body)
                    .tag(ExchangePolicy.class, policy).build();
        } catch (IllegalArgumentException ex) {
            throw new IOException(ex);
        }
    }

    /**
     * Only these caller-supplied headers may be forwarded to another origin.
     * Cookies selected by CookieHandler are scoped separately to each request URL.
     */
    private static boolean publicHeadersOnly(Headers headers) {
        for (int index = 0; index < headers.size(); index++) {
            if (!PUBLIC_HEADERS.contains(headers.name(index).toLowerCase(Locale.ROOT))) return false;
        }
        return true;
    }

    private static Response exchange(Interceptor.Chain chain) throws IOException {
        Request request = chain.request();
        ExchangePolicy policy = request.tag(ExchangePolicy.class);
        policy.usingProxy = chain.connection().route().proxy().type() != Proxy.Type.DIRECT;
        CookieHandler handler = CookieHandler.getDefault();
        URI uri = handler == null ? null : request.url().uri();
        if (handler != null) request = addCookies(request, handler.get(uri, request.headers().toMultimap()));

        Response received = chain.proceed(orderLengthHeader(request, policy.lengthPosition));
        try {
            if (handler != null) handler.put(uri, received.headers().toMultimap());
            if (policy.followRedirects) checkRedirect(received, policy.publicRead);
            return received;
        } catch (IOException | RuntimeException ex) {
            received.close();
            throw ex;
        }
    }

    /**
     * Sends the cookies of the cookie handler of the app, as the connection of the platform does.
     * The headers are passed as they are and not parsed.
     */
    private static Request addCookies(Request request, Map<String, List<String>> cookies) {
        Request.Builder withCookies = null;
        for (Map.Entry<String, List<String>> header : cookies.entrySet()) {
            String name = header.getKey();
            if (("Cookie".equalsIgnoreCase(name) || "Cookie2".equalsIgnoreCase(name))
                    && !header.getValue().isEmpty()) {
                if (withCookies == null) withCookies = request.newBuilder();
                withCookies.addHeader(name, String.join("; ", header.getValue()));
            }
        }
        return withCookies == null ? request : withCookies.build();
    }

    /** Moves Content-Length to where the connection of the platform puts it among the headers. */
    private static Request orderLengthHeader(Request request, int position) {
        String contentLength = request.header("Content-Length");
        if (contentLength == null) return request;

        Headers headers = request.headers();
        Headers.Builder ordered = new Headers.Builder();
        int index = 0;
        for (int header = 0; header < headers.size(); header++) {
            String name = headers.name(header);
            if ("Content-Length".equalsIgnoreCase(name)) continue;
            if (index++ == position) ordered.add("Content-Length", contentLength);
            ordered.add(name, headers.value(header));
        }
        if (index <= position) ordered.add("Content-Length", contentLength);
        return request.newBuilder().headers(ordered.build()).build();
    }

    private static void checkRedirect(Response response, boolean publicRead) throws ProtocolException {
        int code = response.code();
        if (code != 300 && code != 301 && code != 302 && code != 303 && code != 307 && code != 308) return;
        String location = response.header("Location");
        if (location == null) return;

        Request request = response.request();
        HttpUrl from = request.url();
        HttpUrl to = from.resolve(location);
        // OkHttp already declines redirects to a different scheme.
        if (to == null || !from.scheme().equals(to.scheme())) return;
        if ((code == 307 || code == 308) && request.body() != null) {
            throw new ProtocolException("Redirect would replay an HTTP request body");
        }
        if (!publicRead && (!from.host().equals(to.host()) || from.port() != to.port())) {
            throw new ProtocolException("Cross-origin redirect blocked for a private HTTP request");
        }
    }

    private static String statusLine(Response response) {
        String protocol = response.protocol() == Protocol.HTTP_1_0 ? "HTTP/1.0" : "HTTP/1.1";
        return protocol + ' ' + response.code() + ' ' + response.message();
    }

    /**
     * @param statusLine Value of the null key, or null to leave the key out.
     */
    private static Map<String, List<String>> headerMap(Headers headers, String statusLine) {
        // Header names are found whatever their case, as with the connection of the platform.
        Map<String, List<String>> result = new TreeMap<>(Comparator.nullsFirst(String.CASE_INSENSITIVE_ORDER));
        for (int index = 0; index < headers.size(); index++) {
            result.computeIfAbsent(headers.name(index), unused -> new ArrayList<>(1)).add(headers.value(index));
        }
        result.replaceAll((name, values) -> Collections.unmodifiableList(values));
        if (statusLine != null) result.put(null, Collections.singletonList(statusLine));
        return Collections.unmodifiableMap(result);
    }

    private static final class ExchangePolicy {
        final boolean followRedirects;
        final boolean publicRead;
        final int lengthPosition;
        boolean usingProxy;

        ExchangePolicy(boolean followRedirects, boolean publicRead, int lengthPosition) {
            this.followRedirects = followRedirects;
            this.publicRead = publicRead;
            this.lengthPosition = lengthPosition;
        }
    }

    private static final class BufferedBody extends ByteArrayOutputStream {
        RequestBody asRequestBody(boolean chunked) {
            return new RequestBody() {
                @Override
                public MediaType contentType() {
                    // The content type is a header of the request.
                    return null;
                }

                @Override
                public long contentLength() {
                    return chunked ? -1 : count;
                }

                @Override
                public boolean isOneShot() {
                    return true;
                }

                @Override
                public void writeTo(BufferedSink sink) throws IOException {
                    sink.write(buf, 0, count);
                }
            };
        }
    }
}
