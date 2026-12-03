package com.bethanysbakery.admin.core.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.bethanysbakery.admin.core.network.BearerInterceptor;

import java.util.concurrent.atomic.AtomicReference;

import mockwebserver3.MockResponse;
import mockwebserver3.MockWebServer;
import mockwebserver3.RecordedRequest;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.HttpUrl;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class BearerInterceptorTest {

    private MockWebServer server;

    @BeforeEach
    void setUp() throws Exception {
        server = new MockWebServer();
        server.start();
    }

    @AfterEach
    void tearDown() throws Exception {
        server.close();
    }

    @Test
    void accessTokenAttachedAsBearer() throws Exception {
        AtomicReference<String> token = new AtomicReference<>("access-123");
        OkHttpClient client = new OkHttpClient.Builder()
                .addInterceptor(new BearerInterceptor(token::get))
                .build();
        server.enqueue(new MockResponse.Builder().code(200).body("ok").build());

        Request request = new Request.Builder().url(server.url("/")).build();
        client.newCall(request).execute().close();

        RecordedRequest recorded = server.takeRequest();
        assertEquals("Bearer access-123", recorded.getHeaders().get("Authorization"));
    }

    @Test
    void noTokenMeansNoAuthorizationHeader() throws Exception {
        AtomicReference<String> token = new AtomicReference<>(null);
        OkHttpClient client = new OkHttpClient.Builder()
                .addInterceptor(new BearerInterceptor(token::get))
                .build();
        server.enqueue(new MockResponse.Builder().code(200).body("ok").build());

        Request request = new Request.Builder().url(server.url("/")).build();
        client.newCall(request).execute().close();

        RecordedRequest recorded = server.takeRequest();
        assertNull(recorded.getHeaders().get("Authorization"));
    }

    @Test
    void tokenReadAtRequestTime() throws Exception {
        AtomicReference<String> token = new AtomicReference<>("first");
        OkHttpClient client = new OkHttpClient.Builder()
                .addInterceptor(new BearerInterceptor(token::get))
                .build();
        server.enqueue(new MockResponse.Builder().code(200).body("ok").build());
        server.enqueue(new MockResponse.Builder().code(200).body("ok").build());

        client.newCall(new Request.Builder().url(server.url("/a")).build()).execute().close();
        token.set("second");
        client.newCall(new Request.Builder().url(server.url("/b")).build()).execute().close();

        assertEquals("Bearer first", server.takeRequest().getHeaders().get("Authorization"));
        assertEquals("Bearer second", server.takeRequest().getHeaders().get("Authorization"));
    }
}
