package org.ias.infrastructure.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("app.transfer")
public record TransferProperties(@DefaultValue("3000000") long dailyLimit) {
}
