package com.ashley.ceconomy.trades;

import com.ashley.ceconomy.internal.com.google.auth.oauth2.AccessToken;
import com.ashley.ceconomy.internal.com.google.auth.oauth2.GoogleCredentials;
import com.ashley.ceconomy.internal.com.google.auth.oauth2.ServiceAccountCredentials;
import com.ashley.ceconomy.internal.com.google.api.client.testing.http.MockHttpTransport;
import com.ashley.ceconomy.internal.com.google.api.client.testing.http.MockLowLevelHttpRequest;
import com.ashley.ceconomy.internal.com.google.api.client.testing.http.MockLowLevelHttpResponse;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.io.IOException;
import java.nio.file.*;
import java.security.KeyPairGenerator;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import static org.junit.jupiter.api.Assertions.*;

class TradeSheetAuthenticationTest {
    @TempDir Path directory;

    @Test void libraryRefreshesExpiredTokensAndReusesValidTokens() throws Exception {
        AtomicInteger refreshes = new AtomicInteger();
        AtomicInteger loads = new AtomicInteger();
        GoogleCredentials credentials = new GoogleCredentials() {
            @Override public AccessToken refreshAccessToken() {
                int number = refreshes.incrementAndGet();
                return new AccessToken("test-token-" + number,
                        new Date(number == 1 ? 0 : System.currentTimeMillis() + 3_600_000));
            }
        };
        var auth = new TradeSheetAuthentication(path -> { loads.incrementAndGet(); return credentials; }, () -> "external");
        assertEquals("test-token-1", auth.token(directory.resolve("account.json").toString()));
        assertEquals("test-token-2", auth.token(directory.resolve("account.json").toString()));
        assertEquals("test-token-2", auth.token(directory.resolve("account.json").toString()));
        assertEquals(2, refreshes.get());
        assertEquals(1, loads.get());
    }

    @Test void blankPathSupportsExternalTokenAndConfiguredFileTakesPrecedence() throws Exception {
        var auth = new TradeSheetAuthentication(path -> GoogleCredentials.create(
                new AccessToken("service", new Date(System.currentTimeMillis() + 3_600_000))), () -> "external");
        assertEquals("external", auth.token(""));
        assertEquals("service", auth.token(directory.resolve("account.json").toString()));
        assertEquals("external", auth.token(""));
        assertThrows(IOException.class, () -> new TradeSheetAuthentication(path -> null, () -> null).token(""));
    }

    @Test void invalidExternalTokenCannotAppearInDownloadError() {
        var settings = new TradeSheetClient.Settings("test-sheet", "Trades", "", true);
        var auth = new TradeSheetAuthentication(path -> null, () -> "secret-access-token\ninvalid");
        IOException failure = assertThrows(IOException.class, () -> TradeSheetClient.download(settings, auth));
        assertNull(failure.getCause());
        assertFalse(failure.getMessage().contains("secret-access-token"));
    }

    @Test void changedPathLoadsNewCredentialsAndFailedLoadCanBeRetried() throws Exception {
        AtomicInteger loads = new AtomicInteger();
        var auth = new TradeSheetAuthentication(path -> {
            if (loads.incrementAndGet() == 1) throw new IOException("private-key-secret");
            return GoogleCredentials.create(new AccessToken(path.getFileName().toString(),
                    new Date(System.currentTimeMillis() + 3_600_000)));
        }, () -> "external");
        String file = directory.resolve("one.json").toString();
        IOException error = assertThrows(IOException.class, () -> auth.token(file));
        assertNull(error.getCause());
        assertFalse(error.getMessage().contains("private-key-secret"));
        assertEquals("one.json", auth.token(file));
        assertEquals("two.json", auth.token(directory.resolve("two.json").toString()));
        assertEquals(3, loads.get());
    }

    @Test void tokenEndpointFailureIsRedactedAndRetryRecovers() throws Exception {
        AtomicInteger attempts = new AtomicInteger();
        var auth = new TradeSheetAuthentication(path -> new GoogleCredentials() {
            @Override public AccessToken refreshAccessToken() throws IOException {
                if (attempts.incrementAndGet() == 1) throw new IOException("secret-token-and-key");
                return new AccessToken("recovered", new Date(System.currentTimeMillis() + 3_600_000));
            }
        }, () -> "external");
        IOException error = assertThrows(IOException.class, () -> auth.token("account.json"));
        assertNull(error.getCause());
        assertFalse(error.getMessage().contains("secret-token-and-key"));
        assertEquals("recovered", auth.token("account.json"));
    }

    @Test void readsServiceAccountJsonWithOnlyReadonlyScope() throws Exception {
        var generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        String key = "-----BEGIN PRIVATE KEY-----\n" + Base64.getMimeEncoder(64, new byte[]{'\n'})
                .encodeToString(generator.generateKeyPair().getPrivate().getEncoded()) + "\n-----END PRIVATE KEY-----\n";
        JsonObject json = new JsonObject();
        json.addProperty("type", "service_account");
        json.addProperty("client_id", "test-client");
        json.addProperty("client_email", "test@example.invalid");
        json.addProperty("private_key_id", "test-key");
        json.addProperty("private_key", key);
        Path file = directory.resolve("generated-test-credentials.json");
        Files.writeString(file, json.toString());
        var credentials = (ServiceAccountCredentials) TradeSheetAuthentication.loadServiceAccount(file);
        assertEquals(Set.of(TradeSheetAuthentication.READONLY_SCOPE), Set.copyOf(credentials.getScopes()));
        AtomicInteger requests = new AtomicInteger();
        var transport = new MockHttpTransport() {
            @Override public MockLowLevelHttpRequest buildRequest(String method, String url) {
                assertEquals("POST", method);
                assertEquals("https://oauth2.googleapis.com/token", url);
                return new MockLowLevelHttpRequest(url) {
                    @Override public MockLowLevelHttpResponse execute() throws IOException {
                        int request = requests.incrementAndGet();
                        if (request == 1) return new MockLowLevelHttpResponse().setStatusCode(400)
                                .setContentType("application/json")
                                .setContent("{\"error\":\"invalid_grant\",\"error_description\":\"secret-key-detail\"}");
                        String content = java.net.URLDecoder.decode(getContentAsString(), java.nio.charset.StandardCharsets.UTF_8);
                        String jwt = Arrays.stream(content.split("&")).filter(part -> part.startsWith("assertion="))
                                .findFirst().orElseThrow().substring("assertion=".length());
                        var claims = com.google.gson.JsonParser.parseString(new String(Base64.getUrlDecoder()
                                .decode(jwt.split("\\.")[1]), java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
                        assertEquals(TradeSheetAuthentication.READONLY_SCOPE, claims.get("scope").getAsString());
                        return new MockLowLevelHttpResponse().setStatusCode(200).setContentType("application/json")
                                .setContent("{\"access_token\":\"endpoint-token-" + request + "\",\"token_type\":\"Bearer\",\"expires_in\":"
                                        + (request == 2 ? 0 : 3600) + "}");
                    }
                };
            }
        };
        var auth = new TradeSheetAuthentication(path -> credentials.toBuilder()
                .setHttpTransportFactory(() -> transport).build(), () -> "external");
        IOException failure = assertThrows(IOException.class, () -> auth.token(file.toString()));
        assertNull(failure.getCause());
        assertFalse(failure.getMessage().contains("secret-key-detail"));
        assertEquals("endpoint-token-2", auth.token(file.toString()));
        assertEquals("endpoint-token-3", auth.token(file.toString()));
        assertEquals("endpoint-token-3", auth.token(file.toString()));
        assertEquals(3, requests.get());
    }

    @Test void missingMalformedAndWrongTypeFilesFailWithoutLeakingContents() throws Exception {
        var auth = new TradeSheetAuthentication();
        Path file = directory.resolve("account.json");
        assertThrows(IOException.class, () -> auth.token(file.toString()));
        for (String data : List.of("private-key-secret", "{\"type\":\"authorized_user\",\"refresh_token\":\"secret\"}")) {
            Files.writeString(file, data);
            IOException error = assertThrows(IOException.class, () -> auth.token(file.toString()));
            assertNull(error.getCause());
            assertFalse(error.getMessage().contains(data));
        }
    }

    @Test void authenticationFailurePreservesActiveDefinitionsAndLastValidCache() throws Exception {
        Path cache = directory.resolve("Trades.last-valid.json");
        var row = new TradeRow("kept", false, true, "minecraft:stone", 1, false, 50, 50, 0, 0);
        TradeCache.write(cache, List.of(row));
        String original = Files.readString(cache);
        AtomicReference<String> active = new AtomicReference<>("old");
        try (var io = Executors.newSingleThreadExecutor()) {
            var settings = new TradeSheetClient.Settings("test-sheet", "Trades", "", true,
                    directory.resolve("missing.json").toString());
            var reload = TradeReload.run(io, () -> TradeSheetClient.download(settings, new TradeSheetAuthentication()),
                    rows -> CompletableFuture.completedFuture("new"), cache,
                    value -> { active.set(value); return CompletableFuture.completedFuture(null); });
            assertThrows(ExecutionException.class, () -> reload.get(5, TimeUnit.SECONDS));
            assertEquals("old", active.get());
            assertEquals(original, Files.readString(cache));
        }
    }
}
