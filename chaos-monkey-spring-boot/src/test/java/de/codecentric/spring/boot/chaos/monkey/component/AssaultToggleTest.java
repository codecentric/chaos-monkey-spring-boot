/*
 * Copyright 2018-2026 the original author or authors.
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

import de.codecentric.spring.boot.chaos.monkey.assaults.ChaosMonkeyAssault;
import de.codecentric.spring.boot.chaos.monkey.assaults.ChaosMonkeyRequestAssault;
import de.codecentric.spring.boot.chaos.monkey.assaults.ExceptionAssault;
import de.codecentric.spring.boot.chaos.monkey.assaults.LatencyAssault;
import de.codecentric.spring.boot.chaos.monkey.configuration.AssaultProperties;
import de.codecentric.spring.boot.chaos.monkey.configuration.ChaosMonkeyProperties;
import de.codecentric.spring.boot.chaos.monkey.configuration.ChaosMonkeySettings;
import de.codecentric.spring.boot.chaos.monkey.configuration.WatcherProperties;
import de.codecentric.spring.boot.chaos.monkey.configuration.toggles.ChaosToggles;
import de.codecentric.spring.boot.chaos.monkey.configuration.toggles.DefaultChaosToggleNameMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.*;

/**
 * Tests for per-assault toggles (issue #404).
 */
class AssaultToggleTest {

    private AssaultProperties assaultProperties;
    private ChaosMonkeySettings settings;
    private LatencyAssault latencyAssault;
    private ExceptionAssault exceptionAssault;
    private MetricEventPublisher metricEventPublisher;

    @BeforeEach
    void setUp() {
        ChaosMonkeyProperties monkeyProperties = new ChaosMonkeyProperties();
        monkeyProperties.setEnabled(true);
        assaultProperties = new AssaultProperties();
        assaultProperties.setLevel(1);
        assaultProperties.setDeterministic(true);
        assaultProperties.setLatencyActive(true);
        assaultProperties.setExceptionsActive(true);
        settings = new ChaosMonkeySettings(monkeyProperties, assaultProperties, new WatcherProperties());
        latencyAssault = mock(LatencyAssault.class);
        exceptionAssault = mock(ExceptionAssault.class);
        given(latencyAssault.getAssaultName()).willReturn("latency");
        given(exceptionAssault.getAssaultName()).willReturn("exception");
        given(latencyAssault.isActive()).willReturn(true);
        given(exceptionAssault.isActive()).willReturn(true);
        metricEventPublisher = mock(MetricEventPublisher.class);
    }

    private ChaosMonkeyRequestScope scope(ChaosToggles toggles) {
        List<ChaosMonkeyRequestAssault> assaults = List.of(latencyAssault, exceptionAssault);
        return new ChaosMonkeyRequestScope(settings, assaults, List.of(), metricEventPublisher,
                toggles, new DefaultChaosToggleNameMapper("chaos.monkey"));
    }

    @Test
    void assaultNamesAreDerivedFromClassNames() {
        assertEquals("exception", new ExceptionAssault(settings, metricEventPublisher).getAssaultName());
        assertEquals("latency", new LatencyAssault(settings, metricEventPublisher).getAssaultName());
    }

    @Test
    void allActiveAssaultsRunWhenNoTogglesConfigured() {
        scope(name -> true).callChaosMonkey(ChaosTarget.REST_CONTROLLER, "hello");
        verify(latencyAssault, times(1)).attack();
        verify(exceptionAssault, times(0)).attack();
    }

    @Test
    void excludingExceptionAssaultViaConfigLeavesOnlyLatencyAssault() {
        assaultProperties.setAssaultToggles(Map.of("exception", false));
        ChaosMonkeyRequestScope requestScope = scope(name -> true);
        for (int i = 0; i < 20; i++) {
            requestScope.callChaosMonkey(ChaosTarget.REST_CONTROLLER, "hello");
        }
        verify(latencyAssault, times(20)).attack();
        verify(exceptionAssault, never()).attack();
    }

    @Test
    void excludingLatencyAssaultViaConfigLeavesOnlyExceptionAssault() {
        assaultProperties.setAssaultToggles(Map.of("latency", false));
        ChaosMonkeyRequestScope requestScope = scope(name -> true);
        for (int i = 0; i < 20; i++) {
            requestScope.callChaosMonkey(ChaosTarget.REST_CONTROLLER, "hello");
        }
        verify(exceptionAssault, times(20)).attack();
        verify(latencyAssault, never()).attack();
    }

    @Test
    void togglesCanDisassembleAssaultsByFeatureFlagName() {
        ChaosMonkeyRequestScope requestScope = scope(
                name -> !"chaos.monkey.assault.exception".equals(name));
        for (int i = 0; i < 20; i++) {
            requestScope.callChaosMonkey(ChaosTarget.REST_CONTROLLER, "hello");
        }
        verify(latencyAssault, times(20)).attack();
        verify(exceptionAssault, never()).attack();
    }

    @Test
    void disablingAllAssaultsViaTogglesRunsNothing() {
        assaultProperties.setAssaultToggles(Map.of("latency", false, "exception", false));
        ChaosMonkeyRequestScope requestScope = scope(name -> true);
        requestScope.callChaosMonkey(ChaosTarget.REST_CONTROLLER, "hello");
        verify(latencyAssault, never()).attack();
        verify(exceptionAssault, never()).attack();
    }

    @Test
    void toggleNameMapperRespectsConfiguredPrefix() {
        DefaultChaosToggleNameMapper mapper = new DefaultChaosToggleNameMapper("my.app");
        assertEquals("my.app.assault.latency", mapper.mapAssaultName("latency"));
    }
}
