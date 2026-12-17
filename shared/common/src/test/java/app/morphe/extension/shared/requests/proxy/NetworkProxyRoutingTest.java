// Modified by lavinhoque33, 2026-12-03.
// Modified by lavin33, 2026-12-04.

package app.morphe.extension.shared.requests.proxy;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;

import app.morphe.extension.shared.requests.Requester;
import java.io.IOException;
import java.net.ConnectException;
import java.net.HttpURLConnection;
import java.net.URL;
import org.junit.Test;

public class NetworkProxyRoutingTest {
    @Test
    public void requestScopeWinsOverGlobalProxyAndIsRestoredAfterFailure() throws Exception {
        URL url = new URL("https://example.invalid");
        var global = new Connection(url, false);
        var scoped = new Connection(url, false);
        var nested = new Connection(url, false);
        Requester.setConnectionProvider(ignored -> global);
        try {
            Requester.withConnection(ignored -> scoped, () -> {
                assertSame(scoped, Requester.openConnection(url));
                assertSame(scoped, Requester.openDirectConnection(url));
                assertThrows(IOException.class, () -> Requester.withConnection(ignored -> nested, () -> {
                    assertSame(nested, Requester.openConnection(url));
                    throw new IOException("request failed");
                }));
                assertSame(scoped, Requester.openConnection(url));
                return null;
            });
            assertSame(global, Requester.openConnection(url));
        } finally {
            Requester.setConnectionProvider(null);
        }
    }

    @Test
    public void directFallbackKeepsRequestHeadersButNotProxyCredentials() throws Exception {
        URL url = new URL("http://example.invalid");
        var proxy = new Connection(url, true);
        var direct = new Connection(url, false);
        var connection = new ProxyFallbackHttpURLConnection(proxy, direct, ignored -> {});
        connection.setRequestProperty("proxy-authorization", "Basic credentials");
        connection.setRequestProperty("User-Agent", "client");
        connection.getResponseCode();
        connection.getResponseCode();

        assertEquals(1, proxy.connects);
        assertEquals(1, direct.connects);
        assertEquals("Basic credentials", proxy.getRequestProperty("proxy-authorization"));
        assertNull(direct.getRequestProperty("proxy-authorization"));
        assertEquals("client", direct.getRequestProperty("User-Agent"));
    }

    private static final class Connection extends HttpURLConnection {
        private final boolean fails;
        private int connects;

        Connection(URL url, boolean fails) {
            super(url);
            this.fails = fails;
        }

        @Override public void connect() throws IOException {
            connects++;
            if (fails) throw new ConnectException("no proxy available");
        }

        @Override public void disconnect() {}
        @Override public boolean usingProxy() { return fails; }
        @Override public int getResponseCode() { return HTTP_OK; }
    }
}
