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
package de.codecentric.spring.boot.chaos.monkey.endpoints;

import com.fasterxml.jackson.annotation.JsonInclude;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import de.codecentric.spring.boot.chaos.monkey.assaults.KillAppAssault;
import de.codecentric.spring.boot.chaos.monkey.configuration.AssaultException;
import de.codecentric.spring.boot.chaos.monkey.configuration.AssaultProperties;
import de.codecentric.spring.boot.chaos.monkey.configuration.ChaosMonkeyProperties;
import de.codecentric.spring.boot.chaos.monkey.configuration.ChaosMonkeySettings;
import de.codecentric.spring.boot.chaos.monkey.configuration.WatcherProperties;
import de.codecentric.spring.boot.chaos.monkey.endpoints.dto.AssaultPropertiesUpdate;
import de.codecentric.spring.boot.chaos.monkey.endpoints.dto.ChaosMonkeyStatusResponseDto;
import de.codecentric.spring.boot.chaos.monkey.endpoints.dto.WatcherPropertiesUpdate;
import de.codecentric.spring.boot.demo.chaos.monkey.ChaosDemoApplication;
import de.codecentric.spring.boot.demo.chaos.monkey.bean.DemoBean;
import lombok.Data;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.ObjectMapper;

import java.time.OffsetDateTime;
import java.util.Collections;
import java.util.Objects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest(classes = ChaosDemoApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource("classpath:application-test-chaos-monkey-profile.properties")
@AutoConfigureTestRestTemplate
class ChaosMonkeyRequestScopeRestEndpointIntegrationTest {

    private final ObjectMapper objectMapper = JsonMapper.builder()
            .changeDefaultPropertyInclusion(incl -> incl.withValueInclusion(JsonInclude.Include.NON_NULL)).build();

    // NB: We don't want to kill the JVM the tests are running in
    @MockitoBean
    private KillAppAssault.ExitHelper exitHelper;

    @Autowired
    private ChaosMonkeySettings chaosMonkeySettings;

    @Autowired
    private TestRestTemplate testRestTemplate;

    private String baseUrl;

    @BeforeEach
    void setUp(@LocalServerPort int serverPort) {
        baseUrl = "http://localhost:" + serverPort + "/actuator/chaosmonkey";
    }

    @Test
    void disableChaosMonkeyExecutionNotAllowed() {
        ChaosMonkeyProperties chaosMonkeyProperties = new ChaosMonkeyProperties();
        chaosMonkeyProperties.setEnabled(false);
        chaosMonkeySettings.setChaosMonkeyProperties(chaosMonkeyProperties);

        assertEquals(HttpStatus.METHOD_NOT_ALLOWED, postChaosMonkeySettings(chaosMonkeySettings).getStatusCode());
        assertFalse(this.chaosMonkeySettings.getChaosMonkeyProperties().isEnabled());
    }

    @Test
    void getConfiguration() {
        ResponseEntity<ChaosMonkeySettings> chaosMonkeySettingsResult = testRestTemplate.getForEntity(baseUrl, ChaosMonkeySettings.class);

        assertEquals(HttpStatus.OK, chaosMonkeySettingsResult.getStatusCode());
        assertNotNull(chaosMonkeySettingsResult.getBody());
        assertEquals(chaosMonkeySettings.toString(), chaosMonkeySettingsResult.getBody().toString());
    }

    @Test
    void postChaosMonkeySettingsEqualsNull() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<ChaosMonkeySettings> entity = new HttpEntity<>(null, headers);

        ResponseEntity<String> responseEntity = postHttpEntity(entity);
        assertEquals(HttpStatus.METHOD_NOT_ALLOWED, responseEntity.getStatusCode());
    }

    @Test
    void postChaosMonkeySettingsValueObjectAssaultPropertiesNull() {
        ResponseEntity<String> responseEntity = postChaosMonkeySettings(
                new ChaosMonkeySettings(new ChaosMonkeyProperties(), null, new WatcherProperties()));
        assertEquals(HttpStatus.METHOD_NOT_ALLOWED, responseEntity.getStatusCode());
    }

    @Test
    void postChaosMonkeySettingsValueObjectWatcherPropertiesNull() {
        ResponseEntity<String> responseEntity = postChaosMonkeySettings(
                new ChaosMonkeySettings(new ChaosMonkeyProperties(), new AssaultProperties(), null));
        assertEquals(HttpStatus.METHOD_NOT_ALLOWED, responseEntity.getStatusCode());
    }

    // Watcher Tests
    @Test
    void getWatcherConfiguration() {
        ResponseEntity<WatcherProperties> result = testRestTemplate.getForEntity(baseUrl + "/watchers", WatcherProperties.class);

        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertNotNull(result.getBody());
        assertEquals(chaosMonkeySettings.getWatcherProperties().toString(), result.getBody().toString());
    }

    @Test
    void postWatcherConfigurationGoodCase() {

        WatcherPropertiesUpdate watcherProperties = new WatcherPropertiesUpdate();
        watcherProperties.setService(true);

        ResponseEntity<String> result = testRestTemplate.postForEntity(baseUrl + "/watchers", watcherProperties, String.class);

        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertEquals("Watcher config has changed", result.getBody());
    }

    @Test
    void postWatcherConfigurationContainingClass() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<String> entity = new HttpEntity<>("{\"beanClasses\": [\"de.codecentric.spring.boot.demo.chaos.monkey.bean.DemoBean\"]}", headers);
        ResponseEntity<String> result = testRestTemplate.postForEntity(baseUrl + "/watchers", entity, String.class);

        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertEquals("Watcher config has changed", result.getBody());
        assertEquals(chaosMonkeySettings.getWatcherProperties().getBeanClasses(), Collections.singletonList(DemoBean.class));
    }

    // Assault Tests
    @Test
    void getAssaultConfiguration() {
        ResponseEntity<AssaultPropertiesUpdate> result = testRestTemplate.getForEntity(baseUrl + "/assaults", AssaultPropertiesUpdate.class);

        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertEquals(objectMapper.writeValueAsString(chaosMonkeySettings.getAssaultProperties()), objectMapper.writeValueAsString(result.getBody()));
    }

    @Test
    void postAssaultConfigurationGoodCase() {
        AssaultPropertiesUpdate assaultProperties = new AssaultPropertiesUpdate();
        assaultProperties.setLevel(10);
        assaultProperties.setLatencyRangeStart(100);
        assaultProperties.setLatencyRangeEnd(200);
        assaultProperties.setLatencyActive(true);
        assaultProperties.setExceptionsActive(false);
        assaultProperties.setException(new AssaultException());

        // Do not set memory properties - optional :)
        ResponseEntity<String> result = testRestTemplate.postForEntity(baseUrl + "/assaults", assaultProperties, String.class);

        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertEquals("Assault config has changed", result.getBody());
    }

    @Test
    void postMinimalUpdate() {
        @Data
        class MinimalSubmission {

            private int level = 10;
        }

        ResponseEntity<String> result = testRestTemplate.postForEntity(baseUrl + "/assaults", new MinimalSubmission(), String.class);

        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertEquals("Assault config has changed", result.getBody());
    }

    @Test
    void postAssaultConfigurationBadCaseLevelEmpty() {
        AssaultPropertiesUpdate assaultProperties = new AssaultPropertiesUpdate();
        assaultProperties.setLatencyRangeEnd(100);
        assaultProperties.setLatencyRangeStart(200);
        assaultProperties.setLatencyActive(true);

        ResponseEntity<String> result = testRestTemplate.postForEntity(baseUrl + "/assaults", assaultProperties, String.class);

        assertEquals(HttpStatus.BAD_REQUEST, result.getStatusCode());
    }

    @Test
    void postAssaultConfigurationBadCaseLatencyRangeEndEmpty() {
        AssaultPropertiesUpdate assaultProperties = new AssaultPropertiesUpdate();
        assaultProperties.setLevel(1000);
        assaultProperties.setLatencyRangeStart(200);
        assaultProperties.setLatencyActive(true);

        ResponseEntity<String> result = testRestTemplate.postForEntity(baseUrl + "/assaults", assaultProperties, String.class);

        assertEquals(HttpStatus.BAD_REQUEST, result.getStatusCode());
    }

    @Test
    void postAssaultConfigurationBadCaseLatencyRangeStartEmpty() {
        AssaultPropertiesUpdate assaultProperties = new AssaultPropertiesUpdate();
        assaultProperties.setLevel(1000);
        assaultProperties.setLatencyRangeEnd(200);
        assaultProperties.setLatencyActive(true);

        ResponseEntity<String> result = testRestTemplate.postForEntity(baseUrl + "/assaults", assaultProperties, String.class);

        assertEquals(HttpStatus.BAD_REQUEST, result.getStatusCode());
    }

    @Test
    void postAssaultConfigurationBadCaseInvalidExceptionType() {
        AssaultException exception = new AssaultException();
        exception.setType("SomeInvalidException");

        AssaultPropertiesUpdate assaultProperties = new AssaultPropertiesUpdate();
        assaultProperties.setLevel(10);
        assaultProperties.setLatencyRangeEnd(100);
        assaultProperties.setLatencyRangeStart(200);
        assaultProperties.setLatencyActive(true);
        assaultProperties.setExceptionsActive(false);
        assaultProperties.setException(exception);

        ResponseEntity<String> result = testRestTemplate.postForEntity(baseUrl + "/assaults", assaultProperties, String.class);

        assertEquals(HttpStatus.BAD_REQUEST, result.getStatusCode());
    }

    @Test
    void postAssaultConfigurationRejectsUnknownProperty() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<String> entity = new HttpEntity<>("{\"latencyActve\":false}", headers);

        ResponseEntity<String> result = testRestTemplate.postForEntity(baseUrl + "/assaults", entity, String.class);

        assertEquals(HttpStatus.BAD_REQUEST, result.getStatusCode());
    }

    // STATUS
    @Test
    void getStatusIsEnabled() {
        chaosMonkeySettings.getChaosMonkeyProperties().setEnabled(true);

        ResponseEntity<ChaosMonkeyStatusResponseDto> result = testRestTemplate.getForEntity(baseUrl + "/status", ChaosMonkeyStatusResponseDto.class);

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(result.getBody()).isNotNull();
        assertThat(result.getBody().isEnabled()).isTrue();
    }

    @Test
    void getStatusIsDisabled() {
        chaosMonkeySettings.getChaosMonkeyProperties().setEnabled(false);

        ResponseEntity<ChaosMonkeyStatusResponseDto> result = testRestTemplate.getForEntity(baseUrl + "/status", ChaosMonkeyStatusResponseDto.class);

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(result.getBody()).isNotNull();
        assertThat(result.getBody().isEnabled()).isFalse();
    }

    // ENABLE CHAOS MONKEY

    @Test
    void postToEnableChaosMonkey() {
        OffsetDateTime enabledAt = OffsetDateTime.now().withNano(0);
        ResponseEntity<ChaosMonkeyStatusResponseDto> result = testRestTemplate.postForEntity(baseUrl + "/enable", null,
                ChaosMonkeyStatusResponseDto.class);

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(Objects.requireNonNull(result.getBody()).isEnabled()).isTrue();
        assertThat(Objects.requireNonNull(result.getBody()).getEnabledAt()).isAfterOrEqualTo(enabledAt);
    }

    // DISABLE CHAOS MONKEY
    @Test
    void postToDisableChaosMonkey() {
        ResponseEntity<ChaosMonkeyStatusResponseDto> result = testRestTemplate.postForEntity(baseUrl + "/disable", null,
                ChaosMonkeyStatusResponseDto.class);

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(Objects.requireNonNull(result.getBody()).isEnabled()).isEqualTo(false);
        assertThat(Objects.requireNonNull(result.getBody()).getDisabledAt()).isNull();
    }

    @Test
    void postToDisableAfterEnableChaosMonkey() {
        testRestTemplate.postForEntity(baseUrl + "/enable", null, ChaosMonkeyStatusResponseDto.class);

        OffsetDateTime disabledAt = OffsetDateTime.now().withNano(0);
        ResponseEntity<ChaosMonkeyStatusResponseDto> result = testRestTemplate.postForEntity(baseUrl + "/disable", null,
                ChaosMonkeyStatusResponseDto.class);

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(Objects.requireNonNull(result.getBody()).isEnabled()).isEqualTo(false);
        assertThat(Objects.requireNonNull(result.getBody()).getDisabledAt()).isAfterOrEqualTo(disabledAt);
    }

    @Test
    void postToAttackRespondsIfKillAppAssaultIsConfigured() {
        chaosMonkeySettings.getChaosMonkeyProperties().setEnabled(true);
        chaosMonkeySettings.getAssaultProperties().setKillApplicationActive(true);

        ResponseEntity<String> result = testRestTemplate.postForEntity(baseUrl + "/assaults/runtime/attack", null, String.class);
        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(result.getBody()).isEqualTo("Started runtime assaults");
    }

    private ResponseEntity<String> postChaosMonkeySettings(ChaosMonkeySettings chaosMonkeySettings) {

        return this.testRestTemplate.postForEntity(baseUrl, chaosMonkeySettings, String.class);
    }

    private ResponseEntity<String> postHttpEntity(HttpEntity<?> value) {

        return this.testRestTemplate.postForEntity(baseUrl, value, String.class);
    }
}
