/*
 * Copyright 2022-2026 the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package de.codecentric.spring.boot.chaos.monkey.component;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public enum ChaosTarget {
    CONTROLLER("controller", MetricType.CONTROLLER, true),
    REST_CONTROLLER("restController", MetricType.RESTCONTROLLER, true),
    REPOSITORY("repository", MetricType.REPOSITORY, true),
    COMPONENT("component", MetricType.COMPONENT, true),
    SERVICE("service", MetricType.SERVICE, true),
    REST_TEMPLATE("restTemplate", null, false),
    WEB_CLIENT("webClient", null, false),
    REST_CLIENT("restClient", null, false),
    ACTUATOR_HEALTH("actuatorHealth", null, true),
    BEAN("bean", MetricType.BEAN, true);

    @Getter
    private final String name;
    @Getter
    private final MetricType metricType;
    private final boolean watchedCustomServicesSupported;

    public boolean supportsWatchedCustomServices() {
        return watchedCustomServicesSupported;
    }
}
