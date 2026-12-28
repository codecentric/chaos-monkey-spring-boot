/*
 * Copyright 2021-2022 the original author or authors.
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
package de.codecentric.spring.boot.chaos.monkey.configuration.toggles;

import de.codecentric.spring.boot.chaos.monkey.component.ChaosTarget;

public class DefaultChaosToggleNameMapper implements ChaosToggleNameMapper {
    protected final String togglePrefix;

    public DefaultChaosToggleNameMapper(String togglePrefix) {
        this.togglePrefix = togglePrefix;
    }

    @Override
    public String mapName(ChaosTarget type, String name) {
        if (type == null) {
            return togglePrefix + ".unknown";
        }

        return togglePrefix + "." + type.getName();
    }

    @Override
    public String mapAssaultName(String assaultName) {
        return togglePrefix + ".assault." + assaultName;
    }
}
