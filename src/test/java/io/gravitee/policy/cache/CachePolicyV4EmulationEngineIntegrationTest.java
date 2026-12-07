/*
 * Copyright © 2015 The Gravitee team (http://gravitee.io)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.gravitee.policy.cache;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.assertj.core.api.Assertions.assertThat;

import io.gravitee.apim.gateway.tests.sdk.AbstractPolicyTest;
import io.gravitee.apim.gateway.tests.sdk.annotations.DeployApi;
import io.gravitee.apim.gateway.tests.sdk.annotations.GatewayTest;
import io.gravitee.apim.gateway.tests.sdk.policy.PolicyBuilder;
import io.gravitee.apim.gateway.tests.sdk.resource.ResourceBuilder;
import io.gravitee.common.http.HttpHeaders;
import io.gravitee.gateway.api.buffer.Buffer;
import io.gravitee.plugin.policy.PolicyPlugin;
import io.gravitee.plugin.resource.ResourcePlugin;
import io.gravitee.policy.cache.CachedResponse;
import io.gravitee.policy.cache.configuration.CachePolicyConfiguration;
import io.gravitee.policy.cache.frame.CacheFrame;
import io.gravitee.policy.v3.cache.CachePolicyV3;
import io.reactivex.rxjava3.plugins.RxJavaPlugins;
import io.reactivex.rxjava3.schedulers.TestScheduler;
import io.vertx.core.MultiMap;
import io.vertx.core.http.HttpMethod;
import io.vertx.rxjava3.core.http.HttpClient;
import io.vertx.rxjava3.core.http.HttpClientRequest;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@GatewayTest
@DeployApi(
    {
        "/io/gravitee/policy/cache/integration/cacheV3.json",
        "/io/gravitee/policy/cache/integration/cacheV3RefreshDisabled.json",
        "/io/gravitee/policy/cache/integration/cacheV3Overrides.json",
    }
)
public abstract class CachePolicyV4EmulationEngineIntegrationTest extends AbstractPolicyTest<CachePolicyV3, CachePolicyConfiguration> {

    public static final String RESPONSE_FROM_BACKEND_1 = "response from backend";
    public static final String RESPONSE_FROM_BACKEND_2 = "response from backend modified";

    @Override
    public void configurePolicies(Map<String, PolicyPlugin> policies) {
        policies.put("transform-headers", PolicyBuilder.build("transform-headers", TransformHeaderPolicy.class));
        super.configurePolicies(policies);
    }

    @Override
    public void configureResources(Map<String, ResourcePlugin> resources) {
        resources.put("dummy-cache", ResourceBuilder.build("dummy-cache", DummyCacheResource.class));
    }

    @AfterEach
    public void setup() {
        DummyCacheResource.clearCache();
        wiremock.resetAll();
    }

    @Test
    @DisplayName("Should invoke cache instead of backend when doing the same call twice")
    void shouldUseCache(HttpClient client) throws Exception {
        performFirstCall(client);

        wiremock.stubFor(get("/endpoint").willReturn(ok(RESPONSE_FROM_BACKEND_2)));

        final var secondObs = client
            .rxRequest(HttpMethod.GET, "/test")
            .flatMap(HttpClientRequest::rxSend)
            .flatMapPublisher(response -> {
                assertThat(response.statusCode()).isEqualTo(200);
                return response.toFlowable();
            })
            .test();

        secondObs.await(1000, TimeUnit.MILLISECONDS);
        secondObs
            .assertComplete()
            .assertValue(buffer -> {
                assertThat(buffer).hasToString(RESPONSE_FROM_BACKEND_1);
                return true;
            })
            .assertNoErrors();

        // For the second call, we should have called the backend only once (the first time)
        wiremock.verify(1, getRequestedFor(urlPathEqualTo("/endpoint")));
        DummyCacheResource.checkNumberOfCacheEntries(1);
        CachedResponse firstEntry = DummyCacheResource.getFirstEntry();
        assertThat(firstEntry).isNotNull();
        assertThat(firstEntry.body()).hasToString(RESPONSE_FROM_BACKEND_1);
    }

    @Test
    @DisplayName("Should not put client response headers in cache")
    void shouldNotPutClientResponseHeaderInCache(HttpClient client) throws Exception {
        try {
            final AtomicInteger c = new AtomicInteger(0);
            final TestScheduler testScheduler = new TestScheduler();
            RxJavaPlugins.setIoSchedulerHandler(s -> {
                if (c.incrementAndGet() == 2) {
                    // Intercept the scheduler use to store in cache. It should be the second one (first is getCache)
                    return testScheduler;
                }

                return s;
            });

            performFirstCall(client, () -> {
                try {
                    Thread.sleep(1000);
                } catch (Exception ignored) {}
                testScheduler.triggerActions();
            });

            RxJavaPlugins.reset();

            wiremock.stubFor(get("/endpoint").willReturn(ok(RESPONSE_FROM_BACKEND_2)));

            final var secondObs = client
                .rxRequest(HttpMethod.GET, "/test")
                .flatMap(HttpClientRequest::rxSend)
                .flatMapPublisher(response -> {
                    assertThat(response.statusCode()).isEqualTo(200);
                    assertThat(response.headers().contains("X-Transform-Header-Policy"))
                        .withFailMessage("The transform header policy should have been executed")
                        .isTrue();
                    assertThat(response.headers().contains("X-Backend-Header"))
                        .withFailMessage("The X-Backend-Header should have been cached")
                        .isTrue();
                    assertThat(response.headers().contains("X-Client-Header"))
                        .withFailMessage("The X-Client-Header should NOT have been cached")
                        .isFalse();
                    return response.toFlowable();
                })
                .test();

            secondObs.await(1000, TimeUnit.MILLISECONDS);
            secondObs
                .assertComplete()
                .assertValue(buffer -> {
                    assertThat(buffer).hasToString(RESPONSE_FROM_BACKEND_1);
                    return true;
                })
                .assertNoErrors();

            // For the second call, we should have called the backend only once (the first time)
            wiremock.verify(1, getRequestedFor(urlPathEqualTo("/endpoint")));
        } finally {
            RxJavaPlugins.reset();
        }
    }

    @Test
    @DisplayName("Should refresh cache if parameter is present in the header")
    void shouldRefreshCache_UsingHeader(HttpClient client) throws Exception {
        performFirstCall(client);
        DummyCacheResource.checkNumberOfCacheEntries(1);

        // ByPass will not update the cache
        DummyCacheResource.clearCache();

        wiremock.stubFor(get("/endpoint").willReturn(ok(RESPONSE_FROM_BACKEND_2)));

        final var secondObs = client
            .rxRequest(HttpMethod.GET, "/test")
            .flatMap(request -> request.putHeader(CachePolicyV3.X_GRAVITEE_CACHE_ACTION, CacheAction.REFRESH.name()).rxSend())
            .flatMapPublisher(response -> {
                assertThat(response.statusCode()).isEqualTo(200);
                return response.toFlowable();
            })
            .test();

        secondObs.await(1000, TimeUnit.MILLISECONDS);

        secondObs
            .assertComplete()
            .assertValue(buffer -> {
                assertThat(buffer).hasToString(RESPONSE_FROM_BACKEND_2);
                return true;
            })
            .assertNoErrors();

        // For the second call, we should have called the backend a second time
        wiremock.verify(2, getRequestedFor(urlPathEqualTo("/endpoint")));
        DummyCacheResource.checkNumberOfCacheEntries(1);
        CachedResponse firstEntry = DummyCacheResource.getFirstEntry();
        assertThat(firstEntry).isNotNull();
        assertThat(firstEntry.body()).hasToString(RESPONSE_FROM_BACKEND_2);
    }

    @Test
    @DisplayName("Should Refresh cache if parameter is present in the query parameters")
    void shouldRefreshCache_UsingParams(HttpClient client) throws Exception {
        performFirstCall(client);
        DummyCacheResource.checkNumberOfCacheEntries(1);

        // ByPass will not update the cache
        DummyCacheResource.clearCache();

        wiremock.stubFor(get("/endpoint").willReturn(ok(RESPONSE_FROM_BACKEND_2)));

        final var secondObs = client
            .rxRequest(HttpMethod.GET, "/test?cache=" + CacheAction.REFRESH.name())
            .flatMap(HttpClientRequest::rxSend)
            .flatMapPublisher(response -> {
                assertThat(response.statusCode()).isEqualTo(200);
                return response.toFlowable();
            })
            .test();

        secondObs.await(1000, TimeUnit.MILLISECONDS);
        secondObs
            .assertComplete()
            .assertValue(buffer -> {
                assertThat(buffer).hasToString(RESPONSE_FROM_BACKEND_2);
                return true;
            })
            .assertNoErrors();

        // For the second call, we should have called the backend a second time
        wiremock.verify(2, getRequestedFor(urlPathEqualTo("/endpoint")));
        DummyCacheResource.checkNumberOfCacheEntries(1);
        CachedResponse firstEntry = DummyCacheResource.getFirstEntry();
        assertThat(firstEntry).isNotNull();
        assertThat(firstEntry.body()).hasToString(RESPONSE_FROM_BACKEND_2);
    }

    @Test
    @DisplayName("Should bypass cache if parameter is present in the header")
    void shouldBypassCache_UsingHeader(HttpClient client) throws Exception {
        wiremock.stubFor(get("/endpoint").willReturn(ok(RESPONSE_FROM_BACKEND_2)));

        final var obs = client
            .rxRequest(HttpMethod.GET, "/test")
            .flatMap(request -> request.putHeader(CachePolicyV3.X_GRAVITEE_CACHE_ACTION, CacheAction.BY_PASS.name()).rxSend())
            .flatMapPublisher(response -> {
                assertThat(response.statusCode()).isEqualTo(200);
                return response.toFlowable();
            })
            .test();

        obs.await(1000, TimeUnit.MILLISECONDS);

        obs
            .assertComplete()
            .assertValue(buffer -> {
                assertThat(buffer).hasToString(RESPONSE_FROM_BACKEND_2);
                return true;
            })
            .assertNoErrors();

        // For the second call, we should have called the backend a second time
        wiremock.verify(1, getRequestedFor(urlPathEqualTo("/endpoint")));
        DummyCacheResource.checkNumberOfCacheEntries(0);
    }

    @Test
    @DisplayName("Should bypass cache if parameter is present in the query parameters")
    void shouldBypassCache_UsingParams(HttpClient client) throws Exception {
        // ByPass will not update the cache
        DummyCacheResource.clearCache();

        wiremock.stubFor(get("/endpoint").willReturn(ok(RESPONSE_FROM_BACKEND_2)));

        final var obs = client
            .rxRequest(HttpMethod.GET, "/test?cache=" + CacheAction.BY_PASS.name())
            .flatMap(HttpClientRequest::rxSend)
            .flatMapPublisher(response -> {
                assertThat(response.statusCode()).isEqualTo(200);
                return response.toFlowable();
            })
            .test();

        obs.await(1000, TimeUnit.MILLISECONDS);
        obs
            .assertComplete()
            .assertValue(buffer -> {
                assertThat(buffer).hasToString(RESPONSE_FROM_BACKEND_2);
                return true;
            })
            .assertNoErrors();

        // For the second call, we should have called the backend a second time
        wiremock.verify(1, getRequestedFor(urlPathEqualTo("/endpoint")));
        DummyCacheResource.checkNumberOfCacheEntries(0);
    }

    @Test
    @DisplayName("Should invoke cache instead of backend when doing the same call twice and should encode/decode content")
    void shouldUseCache_BinaryContentType(HttpClient client) throws Exception {
        wiremock.stubFor(get("/endpoint").willReturn(ok(RESPONSE_FROM_BACKEND_1).withHeader("Content-Type", "image/png")));

        final var firstObs = client
            .rxRequest(HttpMethod.GET, "/test")
            .flatMap(HttpClientRequest::rxSend)
            .flatMapPublisher(response -> {
                assertThat(response.statusCode()).isEqualTo(200);
                return response.toFlowable();
            })
            .test();

        firstObs.await(1000, TimeUnit.MILLISECONDS);
        firstObs
            .assertComplete()
            .assertValue(buffer -> {
                assertThat(buffer).hasToString(RESPONSE_FROM_BACKEND_1);
                return true;
            })
            .assertNoErrors();

        wiremock.stubFor(get("/endpoint").willReturn(ok(RESPONSE_FROM_BACKEND_2).withHeader("Content-Type", "application/json")));

        final var secondObs = client
            .rxRequest(HttpMethod.GET, "/test")
            .flatMap(HttpClientRequest::rxSend)
            .flatMapPublisher(response -> {
                assertThat(response.statusCode()).isEqualTo(200);
                return response.toFlowable();
            })
            .test();

        secondObs.await(1000, TimeUnit.MILLISECONDS);
        secondObs
            .assertComplete()
            .assertValue(buffer -> {
                assertThat(buffer).hasToString(RESPONSE_FROM_BACKEND_1);
                return true;
            })
            .assertNoErrors();

        // For the second call, we should have called the backend only once (the first time)
        wiremock.verify(1, getRequestedFor(urlPathEqualTo("/endpoint")));
        DummyCacheResource.checkNumberOfCacheEntries(1);
        CachedResponse firstEntry = DummyCacheResource.getFirstEntry();
        assertThat(firstEntry).isNotNull();
        assertThat(firstEntry.body()).hasToString(RESPONSE_FROM_BACKEND_1);
    }

    @Test
    @DisplayName("Should not use cache when backend respond with 503")
    void shouldNotUseCache_BackendStatus503(HttpClient client) throws Exception {
        wiremock.stubFor(get("/endpoint").willReturn(serviceUnavailable()));

        final var obs = client
            .rxRequest(HttpMethod.GET, "/test")
            .flatMap(HttpClientRequest::rxSend)
            .flatMapPublisher(response -> {
                assertThat(response.statusCode()).isEqualTo(503);
                return response.toFlowable();
            })
            .test();

        obs.await(1000, TimeUnit.MILLISECONDS);
        obs.assertComplete().assertNoErrors();

        final var secondObs = client
            .rxRequest(HttpMethod.GET, "/test")
            .flatMap(HttpClientRequest::rxSend)
            .flatMapPublisher(response -> {
                assertThat(response.statusCode()).isEqualTo(503);
                return response.toFlowable();
            })
            .test();

        secondObs.await(1000, TimeUnit.MILLISECONDS);
        secondObs.assertComplete().assertNoErrors();

        // We should have called the backend twice
        wiremock.verify(2, getRequestedFor(urlPathEqualTo("/endpoint")));
        DummyCacheResource.checkNumberOfCacheEntries(0);
    }

    @Test
    @DisplayName("Should not use cache when backend respond with 503 and no response condition")
    void shouldNotUseCache_BackendStatus503NoResponseCondition(HttpClient client) throws Exception {
        wiremock.stubFor(get("/endpoint").willReturn(serviceUnavailable()));

        final var obs = client
            .rxRequest(HttpMethod.GET, "/test-no-response-condition")
            .flatMap(HttpClientRequest::rxSend)
            .flatMapPublisher(response -> {
                assertThat(response.statusCode()).isEqualTo(503);
                return response.toFlowable();
            })
            .test();

        obs.await(1000, TimeUnit.MILLISECONDS);
        obs.assertComplete().assertNoErrors();

        final var secondObs = client
            .rxRequest(HttpMethod.GET, "/test-no-response-condition")
            .flatMap(HttpClientRequest::rxSend)
            .flatMapPublisher(response -> {
                assertThat(response.statusCode()).isEqualTo(503);
                return response.toFlowable();
            })
            .test();

        secondObs.await(1000, TimeUnit.MILLISECONDS);
        secondObs.assertComplete().assertNoErrors();

        // We should have called the backend twice
        wiremock.verify(2, getRequestedFor(urlPathEqualTo("/endpoint")));
        DummyCacheResource.checkNumberOfCacheEntries(0);
    }

    @Test
    @DisplayName("Should NOT refresh cache when allowRefreshAction is disabled")
    void shouldNotRefreshCache_WhenRefreshActionDisabled(HttpClient client) throws Exception {
        wiremock.stubFor(get("/endpoint").willReturn(ok(RESPONSE_FROM_BACKEND_1)));

        final var firstObs = client
            .rxRequest(HttpMethod.GET, "/test-refresh-disabled")
            .flatMap(HttpClientRequest::rxSend)
            .flatMapPublisher(response -> {
                assertThat(response.statusCode()).isEqualTo(200);
                return response.toFlowable();
            })
            .test();

        firstObs.await(1000, TimeUnit.MILLISECONDS);
        firstObs
            .assertComplete()
            .assertValue(buffer -> {
                assertThat(buffer).hasToString(RESPONSE_FROM_BACKEND_1);
                return true;
            })
            .assertNoErrors();

        DummyCacheResource.checkNumberOfCacheEntries(1);

        wiremock.stubFor(get("/endpoint").willReturn(ok(RESPONSE_FROM_BACKEND_2)));

        final var secondObs = client
            .rxRequest(HttpMethod.GET, "/test-refresh-disabled")
            .flatMap(request -> request.putHeader(CachePolicyV3.X_GRAVITEE_CACHE_ACTION, CacheAction.REFRESH.name()).rxSend())
            .flatMapPublisher(response -> {
                assertThat(response.statusCode()).isEqualTo(200);
                return response.toFlowable();
            })
            .test();

        secondObs.await(1000, TimeUnit.MILLISECONDS);
        secondObs
            .assertComplete()
            .assertValue(buffer -> {
                assertThat(buffer).hasToString(RESPONSE_FROM_BACKEND_1);
                return true;
            })
            .assertNoErrors();

        // REFRESH was suppressed: backend called only once
        wiremock.verify(1, getRequestedFor(urlPathEqualTo("/endpoint")));
        DummyCacheResource.checkNumberOfCacheEntries(1);
        CachedResponse firstEntry = DummyCacheResource.getFirstEntry();
        assertThat(firstEntry).isNotNull();
        assertThat(firstEntry.body()).hasToString(RESPONSE_FROM_BACKEND_1);
    }

    @Test
    @DisplayName("Should serve a legacy JSON cache entry as-is without rewriting (rolling-upgrade safety)")
    void shouldServeLegacyEntryWithoutRewriting(HttpClient client) throws Exception {
        // Populate the cache normally, then mutate the stored value to look like a legacy JSON String
        // produced by gravitee-policy-cache <= 4.0.0-alpha.2 (with a distinct body so we can confirm
        // it's what gets served).
        performFirstCall(client);
        DummyCacheResource.checkNumberOfCacheEntries(1);
        String legacyBody = "legacy-served-body";
        DummyCacheResource.replaceFirstEntryValueWith("{\"status\":200,\"headers\":{},\"content\":{\"buffer\":\"" + legacyBody + "\"}}");

        // Stub the backend to a DIFFERENT response — if the policy refetches we'll see this instead
        // of the legacy body. The new policy must NOT refetch.
        wiremock.stubFor(get("/endpoint").willReturn(ok(RESPONSE_FROM_BACKEND_2)));

        final var obs = client
            .rxRequest(HttpMethod.GET, "/test")
            .flatMap(HttpClientRequest::rxSend)
            .flatMapPublisher(response -> {
                assertThat(response.statusCode()).isEqualTo(200);
                return response.toFlowable();
            })
            .test();

        obs.await(2000, TimeUnit.MILLISECONDS);
        obs
            .assertComplete()
            .assertValue(buffer -> {
                // The legacy body must be served as-is, NOT the new backend response.
                assertThat(buffer).hasToString(legacyBody);
                return true;
            })
            .assertNoErrors();

        // Backend was invoked exactly once (the initial populate). No refetch on the legacy hit.
        wiremock.verify(1, getRequestedFor(urlPathEqualTo("/endpoint")));
        // Cache still contains the legacy entry — it was NOT rewritten.
        DummyCacheResource.checkNumberOfCacheEntries(1);
    }

    @Test
    @DisplayName("Should not store a response the backend marked private, no-store or no-cache")
    void should_not_store_a_response_marked_private_or_no_store(HttpClient client) {
        for (String cacheControl : List.of("private", "no-store", "no-cache", "private, no-store")) {
            DummyCacheResource.clearCache();
            wiremock.resetAll();
            wiremock.stubFor(get("/endpoint").willReturn(ok(RESPONSE_FROM_BACKEND_1).withHeader("Cache-Control", cacheControl)));

            assertThat(call(client, Map.of()).body()).as(cacheControl).isEqualTo(RESPONSE_FROM_BACKEND_1);
            wiremock.stubFor(get("/endpoint").willReturn(ok(RESPONSE_FROM_BACKEND_2).withHeader("Cache-Control", cacheControl)));
            assertThat(call(client, Map.of()).body()).as(cacheControl).isEqualTo(RESPONSE_FROM_BACKEND_2);

            wiremock.verify(2, getRequestedFor(urlPathEqualTo("/endpoint")));
            DummyCacheResource.checkNumberOfCacheEntries(0);
        }
    }

    @Test
    @DisplayName("Should not store a response whose Expires date has already passed")
    void should_not_store_a_response_that_is_already_stale(HttpClient client) {
        wiremock.stubFor(get("/endpoint").willReturn(ok(RESPONSE_FROM_BACKEND_1).withHeader("Expires", "Thu, 01 Dec 1994 16:00:00 GMT")));

        call(client, Map.of());
        call(client, Map.of());

        wiremock.verify(2, getRequestedFor(urlPathEqualTo("/endpoint")));
        DummyCacheResource.checkNumberOfCacheEntries(0);
    }

    @Test
    @DisplayName("Should serve a cached response without the Set-Cookie header of the caller that filled the cache")
    void should_not_replay_set_cookie(HttpClient client) {
        wiremock.stubFor(get("/endpoint").willReturn(ok(RESPONSE_FROM_BACKEND_1).withHeader("Set-Cookie", "SESSION=alice")));

        CallResult first = call(client, Map.of());
        assertThat(first.headers().get("Set-Cookie")).isEqualTo("SESSION=alice");
        DummyCacheResource.checkNumberOfCacheEntries(1);
        assertThat(DummyCacheResource.getFirstEntry().headers().containsKey("Set-Cookie")).isFalse();

        CallResult second = call(client, Map.of());
        assertThat(second.body()).isEqualTo(RESPONSE_FROM_BACKEND_1);
        assertThat(second.headers().contains("Set-Cookie")).isFalse();
        wiremock.verify(1, getRequestedFor(urlPathEqualTo("/endpoint")));
    }

    @Test
    @DisplayName("Should not replay a Set-Cookie header held by an entry an earlier version of the policy stored")
    void should_not_replay_set_cookie_stored_by_an_earlier_version(HttpClient client) {
        wiremock.stubFor(get("/endpoint").willReturn(ok(RESPONSE_FROM_BACKEND_1)));
        call(client, Map.of());
        DummyCacheResource.checkNumberOfCacheEntries(1);
        HttpHeaders storedHeaders = new HttpHeaders();
        storedHeaders.add("Set-Cookie", "SESSION=alice");
        storedHeaders.add("X-Backend-Header", "kept");
        DummyCacheResource.replaceFirstEntryValueWith(
            CacheFrame.encode(new CachedResponse(200, storedHeaders, Buffer.buffer(RESPONSE_FROM_BACKEND_1)))
        );

        CallResult replayed = call(client, Map.of());

        assertThat(replayed.body()).isEqualTo(RESPONSE_FROM_BACKEND_1);
        assertThat(replayed.headers().get("X-Backend-Header")).isEqualTo("kept");
        assertThat(replayed.headers().contains("Set-Cookie")).isFalse();
        wiremock.verify(1, getRequestedFor(urlPathEqualTo("/endpoint")));
    }

    @Test
    @DisplayName("Should keep the entries of callers with different Authorization headers apart")
    void should_not_share_entries_between_requests_with_different_authorization_headers(HttpClient client) {
        wiremock.stubFor(get("/endpoint").withHeader("Authorization", equalTo("Bearer alice")).willReturn(ok("alice data")));
        wiremock.stubFor(get("/endpoint").withHeader("Authorization", equalTo("Bearer bob")).willReturn(ok("bob data")));

        assertThat(call(client, Map.of("Authorization", "Bearer alice")).body()).isEqualTo("alice data");
        DummyCacheResource.checkNumberOfCacheEntries(1);
        assertThat(call(client, Map.of("Authorization", "Bearer bob")).body()).isEqualTo("bob data");
        DummyCacheResource.checkNumberOfCacheEntries(2);
        assertThat(call(client, Map.of("Authorization", "Bearer alice")).body()).isEqualTo("alice data");

        wiremock.verify(1, getRequestedFor(urlPathEqualTo("/endpoint")).withHeader("Authorization", equalTo("Bearer alice")));
        wiremock.verify(1, getRequestedFor(urlPathEqualTo("/endpoint")).withHeader("Authorization", equalTo("Bearer bob")));
    }

    @Test
    @DisplayName("Should not serve the cached answer of an authenticated caller to a caller the backend refuses")
    void should_not_replay_authenticated_response_to_a_different_caller(HttpClient client) {
        wiremock.stubFor(get("/endpoint").withHeader("Cookie", equalTo("SESSION=alice")).willReturn(ok("alice data")));
        wiremock.stubFor(get("/endpoint").withHeader("Cookie", absent()).willReturn(unauthorized()));

        assertThat(call(client, Map.of("Cookie", "SESSION=alice")).body()).isEqualTo("alice data");
        DummyCacheResource.checkNumberOfCacheEntries(1);

        assertThat(call(client, Map.of()).status()).isEqualTo(401);
        wiremock.verify(2, getRequestedFor(urlPathEqualTo("/endpoint")));
    }

    @Test
    @DisplayName("Should store a response marked no-store when the publisher overrides the backend's cache directives")
    void should_store_a_response_marked_no_store_when_the_publisher_overrides_backend_directives(HttpClient client) {
        wiremock.stubFor(
            get("/endpoint").willReturn(
                ok(RESPONSE_FROM_BACKEND_1)
                    .withHeader("Cache-Control", "no-cache, no-store, max-age=0")
                    .withHeader("Set-Cookie", "SESSION=alice")
            )
        );

        call(client, "/test-overrides", Map.of());
        DummyCacheResource.checkNumberOfCacheEntries(1);
        CallResult second = call(client, "/test-overrides", Map.of());

        assertThat(second.body()).isEqualTo(RESPONSE_FROM_BACKEND_1);
        assertThat(second.headers().contains("Set-Cookie")).isFalse();
        wiremock.verify(1, getRequestedFor(urlPathEqualTo("/endpoint")));
    }

    @Test
    @DisplayName("Should keep an overridden max-age=0 response for the configured time to live, not for a time to live of 0")
    void should_use_the_configured_time_to_live_when_the_backend_sends_max_age_zero(HttpClient client) {
        wiremock.stubFor(
            get("/endpoint").willReturn(ok(RESPONSE_FROM_BACKEND_1).withHeader("Cache-Control", "no-cache, no-store, max-age=0"))
        );

        call(client, "/test-overrides", Map.of());

        DummyCacheResource.checkNumberOfCacheEntries(1);
        assertThat(DummyCacheResource.getFirstEntryTimeToLive()).isEqualTo(600);
    }

    @Test
    @DisplayName("Should share entries between callers with different credentials when the publisher allows it")
    void should_share_entries_across_credentials_when_the_publisher_allows_it(HttpClient client) {
        wiremock.stubFor(get("/endpoint").willReturn(ok(RESPONSE_FROM_BACKEND_1)));

        call(client, "/test-overrides", Map.of("Authorization", "Bearer alice"));
        DummyCacheResource.checkNumberOfCacheEntries(1);

        assertThat(call(client, "/test-overrides", Map.of("Authorization", "Bearer bob")).body()).isEqualTo(RESPONSE_FROM_BACKEND_1);
        wiremock.verify(1, getRequestedFor(urlPathEqualTo("/endpoint")));
    }

    private record CallResult(int status, MultiMap headers, String body) {}

    private CallResult call(HttpClient client, Map<String, String> requestHeaders) {
        return call(client, "/test", requestHeaders);
    }

    private CallResult call(HttpClient client, String path, Map<String, String> requestHeaders) {
        return client
            .rxRequest(HttpMethod.GET, path)
            .flatMap(request -> {
                requestHeaders.forEach(request::putHeader);
                return request.rxSend();
            })
            .flatMap(response -> response.rxBody().map(body -> new CallResult(response.statusCode(), response.headers(), body.toString())))
            .blockingGet();
    }

    private void performFirstCall(HttpClient client) throws InterruptedException {
        performFirstCall(client, () -> {});
    }

    private void performFirstCall(HttpClient client, Runnable action) throws InterruptedException {
        wiremock.stubFor(
            get("/endpoint").willReturn(ok(RESPONSE_FROM_BACKEND_1).withHeader("X-Backend-Header", "This_Header_Should_Be_Cached"))
        );

        final var obs = client
            .rxRequest(HttpMethod.GET, "/test")
            .flatMap(httpClientRequest -> {
                httpClientRequest.headers().add("X-First-Call", "True");
                return httpClientRequest.rxSend();
            })
            .flatMapPublisher(response -> {
                assertThat(response.statusCode()).isEqualTo(200);
                return response.toFlowable();
            })
            .test();

        action.run();

        obs.await(30000, TimeUnit.MILLISECONDS);
        obs
            .assertComplete()
            .assertValue(buffer -> {
                assertThat(buffer).hasToString(RESPONSE_FROM_BACKEND_1);
                return true;
            })
            .assertNoErrors();

        wiremock.verify(1, getRequestedFor(urlPathEqualTo("/endpoint")));
    }
}
