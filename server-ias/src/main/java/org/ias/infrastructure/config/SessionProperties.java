package org.ias.infrastructure.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("app.session")
public record SessionProperties(
        @DefaultValue("C-1001") String userId,
        @DefaultValue("3m") Duration timeout,
        @DefaultValue("SESSION") String cookieName,
        @DefaultValue("false") boolean cookieSecure) {
}
