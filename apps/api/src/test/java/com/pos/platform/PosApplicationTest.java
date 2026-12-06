package com.pos.platform;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

import static org.assertj.core.api.Assertions.assertThat;

class PosApplicationTest {

    @Test
    void applicationModulesShouldBeDiscoverable() {
        ApplicationModules modules = ApplicationModules.of("com.pos");

        assertThat(modules.stream().map(module -> module.getName()).toList())
                .contains("platform", "identity", "tenancy", "catalog", "billing", "reporting", "audit", "notifications");
        modules.verify();
    }
}
