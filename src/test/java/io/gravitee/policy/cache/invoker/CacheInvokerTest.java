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
package io.gravitee.policy.cache.invoker;

import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import io.gravitee.common.http.HttpHeaders;
import io.gravitee.common.util.LinkedMultiValueMap;
import io.gravitee.common.util.MultiValueMap;
import io.gravitee.el.TemplateContext;
import io.gravitee.el.TemplateEngine;
import io.gravitee.gateway.api.http.HttpHeaderNames;
import io.gravitee.gateway.reactive.api.context.ExecutionContext;
import io.gravitee.gateway.reactive.api.context.HttpExecutionContext;
import io.gravitee.gateway.reactive.api.context.HttpRequest;
import io.gravitee.gateway.reactive.api.context.Response;
import io.gravitee.gateway.reactive.api.invoker.Invoker;
import io.gravitee.policy.cache.CacheAction;
import io.gravitee.policy.cache.configuration.CachePolicyConfiguration;
import io.gravitee.policy.cache.configuration.CacheScope;
import io.gravitee.resource.api.ResourceManager;
import io.gravitee.resource.cache.api.Cache;
import io.gravitee.resource.cache.api.CacheResource;
import java.util.List;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.jupiter.api.DisplayNameGeneration;
import org.junit.jupiter.api.DisplayNameGenerator;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.mockito.junit.MockitoJUnitRunner;
import org.springframework.test.util.ReflectionTestUtils;

@DisplayNameGeneration(DisplayNameGenerator.ReplaceUnderscores.class)
@RunWith(MockitoJUnitRunner.class)
public class CacheInvokerTest {

    @Mock
    private HttpExecutionContext httpExecutionContext;

    @Mock
    private CachePolicyConfiguration cachePolicyConfiguration;

    @Mock
    private Invoker delegateInvoker;

    @Mock
    private Cache cache;

    @Mock
    private CacheAction action;

    @Mock
    protected HttpRequest request;

    @org.junit.jupiter.api.BeforeEach
    void stubExecutionContextLogger() {
        org.mockito.Mockito.lenient()
            .when(httpExecutionContext.withLogger(org.mockito.ArgumentMatchers.any()))
            .thenReturn(org.slf4j.LoggerFactory.getLogger(getClass()));
    }

    private CacheInvoker cacheInvoker;

    @Before
    public void init() {
        MockitoAnnotations.openMocks(this);
        cacheInvoker = new CacheInvoker(delegateInvoker, cache, action, cachePolicyConfiguration);
    }

    @Test
    public void should_usecachecontrol_smaxage() {
        final var httpHeaders = new HttpHeaders();
        httpHeaders.add(HttpHeaderNames.CACHE_CONTROL, "max-age=600, no-cache, no-store, smax-age=300");
        httpHeaders.add(HttpHeaderNames.EXPIRES, "Thu, 01 Dec 1994 16:00:00 GMT");

        long timeToLive = cacheInvoker.timeToLiveFromResponse(httpHeaders);
        Assert.assertEquals(300, timeToLive);
    }

    @Test
    public void should_usecachecontrol_maxage() {
        final var httpHeaders = new HttpHeaders();
        httpHeaders.add(HttpHeaderNames.CACHE_CONTROL, "max-age=600, no-cache, no-store");
        httpHeaders.add(HttpHeaderNames.EXPIRES, "Thu, 01 Dec 1994 16:00:00 GMT");

        long timeToLive = cacheInvoker.timeToLiveFromResponse(httpHeaders);
        Assert.assertEquals(600, timeToLive);
    }

    @Test
    public void should_usecachecontrol_expires_past() {
        final var httpHeaders = new HttpHeaders();
        httpHeaders.add(HttpHeaderNames.CACHE_CONTROL, "no-cache, no-store");
        httpHeaders.add(HttpHeaderNames.EXPIRES, "Thu, 01 Dec 1994 16:00:00 GMT");

        long timeToLive = cacheInvoker.timeToLiveFromResponse(httpHeaders);
        Assert.assertEquals(-1, timeToLive);
    }

    @Test
    public void should_useconfigurationttl() {
        final var httpHeaders = new HttpHeaders();
        httpHeaders.add(HttpHeaderNames.CACHE_CONTROL, "no-cache, no-store");
        httpHeaders.add(HttpHeaderNames.EXPIRES, "Thu, 01 Dec 1994 16:00:00 GMT");

        when(cachePolicyConfiguration.isUseResponseCacheHeaders()).thenReturn(false);
        when(cachePolicyConfiguration.getTimeToLiveSeconds()).thenReturn(10L);
        long timeToLive = cacheInvoker.resolveTimeToLive(httpHeaders);
        Assert.assertEquals(10, timeToLive);
    }

    @Test
    public void should_useconfigurationttl_whenmaxageprovided() {
        final var httpHeaders = new HttpHeaders();
        httpHeaders.add(HttpHeaderNames.CACHE_CONTROL, "max-age=600, no-cache, no-store");
        httpHeaders.add(HttpHeaderNames.EXPIRES, "Thu, 01 Dec 1994 16:00:00 GMT");

        when(cachePolicyConfiguration.isUseResponseCacheHeaders()).thenReturn(true);
        when(cachePolicyConfiguration.getTimeToLiveSeconds()).thenReturn(10L);
        long timeToLive = cacheInvoker.resolveTimeToLive(httpHeaders);
        Assert.assertEquals(10, timeToLive);
    }

    @Test
    public void shouldTrueIfEvaluateWithNoCondition() {
        var response = mock(Response.class);
        when(response.status()).thenReturn(200);
        Boolean evaluate = ReflectionTestUtils.invokeMethod(cacheInvoker, "evaluate", mock(ExecutionContext.class), response, null);

        assertTrue(evaluate);
    }

    @Test
    public void shouldTrueIfEvaluateWithEmptyCondition() {
        var response = mock(Response.class);
        when(response.status()).thenReturn(200);
        Boolean evaluate = ReflectionTestUtils.invokeMethod(cacheInvoker, "evaluate", mock(ExecutionContext.class), response, "");

        assertTrue(evaluate);
    }

    @Test
    public void shouldTrueIfEvaluationTrue() {
        var executionContext = mock(ExecutionContext.class);
        TemplateEngine templateEngine = mock(TemplateEngine.class);
        TemplateContext templateContext = mock(TemplateContext.class);
        when(executionContext.getTemplateEngine()).thenReturn(templateEngine);
        when(templateEngine.getTemplateContext()).thenReturn(templateContext);
        when(templateEngine.getValue(eq("true"), eq(Boolean.class))).thenReturn(Boolean.TRUE);

        Boolean evaluate = ReflectionTestUtils.invokeMethod(cacheInvoker, "evaluate", executionContext, mock(Response.class), "true");

        assertTrue(evaluate);
    }

    @Test
    public void shouldFalseIfEvaluationFalse() {
        var executionContext = mock(ExecutionContext.class);
        TemplateEngine templateEngine = mock(TemplateEngine.class);
        TemplateContext templateContext = mock(TemplateContext.class);
        when(executionContext.getTemplateEngine()).thenReturn(templateEngine);
        when(templateEngine.getTemplateContext()).thenReturn(templateContext);
        when(templateEngine.getValue(eq("false"), eq(Boolean.class))).thenReturn(Boolean.FALSE);

        Boolean evaluate = ReflectionTestUtils.invokeMethod(cacheInvoker, "evaluate", executionContext, mock(Response.class), "false");

        assertFalse(evaluate);
    }

    @Test
    public void shouldHashKeyUsingQueryParametersInAnyOrder() {
        final MultiValueMap<String, String> queryParams = new LinkedMultiValueMap<>();

        ResourceManager resourceManager = mock(ResourceManager.class);
        when(httpExecutionContext.getComponent(ResourceManager.class)).thenReturn(resourceManager);
        when(resourceManager.getResource(any(), eq(CacheResource.class))).thenReturn(mock(CacheResource.class));
        when(cachePolicyConfiguration.getScope()).thenReturn(CacheScope.API);
        when(httpExecutionContext.request()).thenReturn(request);
        when(request.path()).thenReturn("/test");
        when(request.parameters()).thenReturn(queryParams);
        when(request.headers()).thenReturn(mock());

        queryParams.add("foo", "a");
        queryParams.add("foo", "b");
        queryParams.add("bar", "c");
        queryParams.add("bar", "d");

        String hash1 = cacheInvoker.hash(httpExecutionContext);

        queryParams.clear();
        queryParams.add("bar", "d");
        queryParams.add("bar", "c");
        queryParams.add("foo", "b");
        queryParams.add("foo", "a");

        String hash2 = cacheInvoker.hash(httpExecutionContext);

        assertEquals(hash1, hash2);

        queryParams.clear();

        String hash3 = cacheInvoker.hash(httpExecutionContext);

        assertNotEquals(hash2, hash3);
    }

    @Test
    public void should_use_the_configured_ttl_when_the_response_ttl_is_zero() {
        final var httpHeaders = new HttpHeaders();
        httpHeaders.add(HttpHeaderNames.CACHE_CONTROL, "no-cache, no-store, max-age=0");

        when(cachePolicyConfiguration.isUseResponseCacheHeaders()).thenReturn(true);
        when(cachePolicyConfiguration.getTimeToLiveSeconds()).thenReturn(10L);

        Assert.assertEquals(10, cacheInvoker.resolveTimeToLive(httpHeaders));
    }

    @Test
    public void should_read_every_cache_control_line_for_the_time_to_live() {
        final var httpHeaders = new HttpHeaders();
        httpHeaders.add(HttpHeaderNames.CACHE_CONTROL, "public");
        httpHeaders.add(HttpHeaderNames.CACHE_CONTROL, "max-age=300");

        Assert.assertEquals(300, cacheInvoker.timeToLiveFromResponse(httpHeaders));
    }

    @Test
    public void should_add_a_credential_digest_to_the_key() {
        givenARequestToHash();

        String anonymousKey = cacheInvoker.hash(httpExecutionContext);
        when(request.headers().getAll(HttpHeaderNames.AUTHORIZATION)).thenReturn(List.of("Bearer alice"));
        String aliceKey = cacheInvoker.hash(httpExecutionContext);
        when(request.headers().getAll(HttpHeaderNames.AUTHORIZATION)).thenReturn(List.of("Bearer bob"));
        String bobKey = cacheInvoker.hash(httpExecutionContext);

        assertNotEquals(anonymousKey, aliceKey);
        assertNotEquals(aliceKey, bobKey);
        assertTrue(aliceKey.startsWith(anonymousKey));
    }

    @Test
    public void should_not_add_a_credential_digest_to_the_key_when_entries_are_shared_across_credentials() {
        givenARequestToHash();
        when(cachePolicyConfiguration.isShareEntriesAcrossCredentials()).thenReturn(true);

        String anonymousKey = cacheInvoker.hash(httpExecutionContext);
        lenient().when(request.headers().getAll(HttpHeaderNames.AUTHORIZATION)).thenReturn(List.of("Bearer alice"));

        assertEquals(anonymousKey, cacheInvoker.hash(httpExecutionContext));
    }

    private void givenARequestToHash() {
        ResourceManager resourceManager = mock(ResourceManager.class);
        CacheResource<?> cacheResource = mock(CacheResource.class);
        when(httpExecutionContext.getComponent(ResourceManager.class)).thenReturn(resourceManager);
        when(resourceManager.getResource(any(), eq(CacheResource.class))).thenReturn(cacheResource);
        when(cacheResource.keySeparator()).thenReturn("_");
        when(cachePolicyConfiguration.getScope()).thenReturn(CacheScope.API);
        when(httpExecutionContext.request()).thenReturn(request);
        when(request.path()).thenReturn("/test");
        when(request.parameters()).thenReturn(new LinkedMultiValueMap<>());
        when(request.headers()).thenReturn(mock());
    }
}
