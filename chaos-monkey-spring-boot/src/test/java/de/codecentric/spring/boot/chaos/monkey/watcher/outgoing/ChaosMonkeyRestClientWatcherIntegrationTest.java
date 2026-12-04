/*
 * Copyright 2026 the original author or authors.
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
package de.codecentric.spring.boot.chaos.monkey.watcher.outgoing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.AssertionsForClassTypes.assertThatThrownBy;

import de.codecentric.spring.boot.demo.chaos.monkey.ChaosDemoApplication;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.RestClient;
import reactor.core.publisher.Mono;
import reactor.netty.DisposableServer;
import reactor.netty.http.server.HttpServer;

class ChaosMonkeyRestClientWatcherIntegrationTest {
    @SpringBootTest(properties = {"chaos.monkey.enabled=true", "chaos.monkey.watcher.rest-client=true",
            "chaos.monkey.assaults.exceptions-active=true",
            "chaos.monkey.assaults.exception.type=org.springframework.web.client.HttpServerErrorException",
            "chaos.monkey.assaults.exception.arguments[0].type=org.springframework.http.HttpStatusCode",
            "chaos.monkey.assaults.exception.arguments[0].value=500"}, classes = {ChaosDemoApplication.class,
                    ManuallyConfiguredRestClientConfiguration.class})
    @ActiveProfiles("chaos-monkey")
    @Nested
    class ExceptionAssaultIntegrationTest {

        @Autowired
        @Qualifier("bootConfiguredRestClient")
        private RestClient bootConfiguredRestClient;

        @Autowired
        @Qualifier("manuallyConfiguredRestClient")
        private RestClient manuallyConfiguredRestClient;

        @Test
        public void testBootConfiguredRestClientExceptionAssault() {
            DisposableServer server = startServer();
            try {
                assertThatThrownBy(() -> bootConfiguredRestClient.get().uri("http://127.0.0.1:" + server.port()).retrieve().toEntity(String.class))
                        .isInstanceOf(HttpServerErrorException.class).hasMessage("500 INTERNAL_SERVER_ERROR");
            } finally {
                server.disposeNow();
            }
        }

        @Test
        void testManuallyConfiguredRestClientExceptionAssault() {
            DisposableServer server = startServer();
            try {
                assertThatThrownBy(
                        () -> manuallyConfiguredRestClient.get().uri("http://127.0.0.1:" + server.port()).retrieve().toEntity(String.class))
                        .isInstanceOf(HttpServerErrorException.class).hasMessage("500 INTERNAL_SERVER_ERROR");
            } finally {
                server.disposeNow();
            }
        }
    }

    @SpringBootTest(properties = {"chaos.monkey.enabled=true", "chaos.monkey.watcher.rest-client=true", "chaos.monkey.assaults.latency-active=true",
            "chaos.monkey.assaults.latency-range-start=500", "chaos.monkey.assaults.latency-range-end=600"}, classes = {ChaosDemoApplication.class})
    @ActiveProfiles("chaos-monkey")
    @Nested
    class LatencyAssaultIntegrationTest {

        @Autowired
        private RestClient restClient;

        @Test
        public void testRestClientLatencyAssault() {
            DisposableServer server = startServer();
            try {
                long start = System.nanoTime();
                String body = restClient.get().uri("http://127.0.0.1:" + server.port()).retrieve().body(String.class);
                long elapsedMillis = (System.nanoTime() - start) / 1_000_000;

                assertThat(body).isEqualTo("OK");
                assertThat(elapsedMillis).isGreaterThanOrEqualTo(500);
            } finally {
                server.disposeNow();
            }
        }
    }

    @SpringBootTest(properties = {"chaos.monkey.enabled=true", "chaos.monkey.watcher.rest-client=false",
            "chaos.monkey.assaults.exceptions-active=true"}, classes = {ChaosDemoApplication.class})
    @ActiveProfiles("chaos-monkey")
    @Nested
    class WatcherDisabledIntegrationTest {

        @Autowired
        private RestClient restClient;

        @Test
        public void testNoChaosWhenWatcherIsDisabled() {
            DisposableServer server = startServer();
            try {
                String body = restClient.get().uri("http://127.0.0.1:" + server.port()).retrieve().body(String.class);
                assertThat(body).isEqualTo("OK");
            } finally {
                server.disposeNow();
            }
        }
    }

    private static DisposableServer startServer() {
        return HttpServer.create().host("127.0.0.1").port(0).handle((request, response) -> response.sendString(Mono.just("OK"))).bindNow();
    }

    @TestConfiguration(proxyBeanMethods = false)
    private static class ManuallyConfiguredRestClientConfiguration {
        @Bean
        RestClient manuallyConfiguredRestClient() {
            return RestClient.create();
        }
    }
}
