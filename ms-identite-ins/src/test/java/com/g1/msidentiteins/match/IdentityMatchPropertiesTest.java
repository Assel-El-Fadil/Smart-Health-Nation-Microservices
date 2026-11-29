package com.g1.msidentiteins.match;

import com.g1.msidentiteins.config.IdentityMatchProperties;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;

class IdentityMatchPropertiesTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(TestConfiguration.class);

    @Test
    void bindsDefaults() {
        contextRunner.run(context -> {
            assertThat(context).hasSingleBean(IdentityMatchProperties.class);
            IdentityMatchProperties properties = context.getBean(IdentityMatchProperties.class);
            assertThat(properties.certain()).isEqualTo(0.92d);
            assertThat(properties.possible()).isEqualTo(0.70d);
            assertThat(properties.ambiguityGap()).isEqualTo(0.05d);
            assertThat(properties.maxCandidates()).isEqualTo(200);
        });
    }

    @Test
    void bindsOverride() {
        contextRunner
                .withPropertyValues("identity.match.certain=0.95")
                .run(context -> {
                    IdentityMatchProperties properties = context.getBean(IdentityMatchProperties.class);
                    assertThat(properties.certain()).isEqualTo(0.95d);
                    assertThat(properties.possible()).isEqualTo(0.70d);
                    assertThat(properties.ambiguityGap()).isEqualTo(0.05d);
                    assertThat(properties.maxCandidates()).isEqualTo(200);
                });
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(IdentityMatchProperties.class)
    static class TestConfiguration {
    }
}
