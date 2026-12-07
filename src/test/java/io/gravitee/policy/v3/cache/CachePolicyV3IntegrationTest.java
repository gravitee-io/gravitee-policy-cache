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
package io.gravitee.policy.v3.cache;

import io.gravitee.apim.gateway.tests.sdk.annotations.DeployApi;
import io.gravitee.apim.gateway.tests.sdk.annotations.GatewayTest;
import io.gravitee.definition.model.ExecutionMode;
import io.gravitee.policy.cache.CachePolicyV4EmulationEngineIntegrationTest;

/**
 * @author Yann TAVERNIER (yann.tavernier at graviteesource.com)
 * @author GraviteeSource Team
 */
@GatewayTest(v2ExecutionMode = ExecutionMode.V3)
@DeployApi(
    {
        "/io/gravitee/policy/cache/integration/cacheV3.json",
        "/io/gravitee/policy/cache/integration/cacheV3NoResponseCondition.json",
        "/io/gravitee/policy/cache/integration/cacheV3RefreshDisabled.json",
        "/io/gravitee/policy/cache/integration/cacheV3Overrides.json",
    }
)
class CachePolicyV3IntegrationTest extends CachePolicyV4EmulationEngineIntegrationTest {}
