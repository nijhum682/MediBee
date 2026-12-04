package com.medibee.appointmentqueueservice.config;

import com.medibee.appointmentqueueservice.security.SecurityProperties;
import java.net.http.HttpClient;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneId;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * Shared infrastructure beans for appointment availability calculation.
 */
@Configuration
@EnableConfigurationProperties({AppointmentProperties.class, SecurityProperties.class})
public class AppointmentConfiguration {

    @Bean
    Clock hospitalClock(AppointmentProperties properties) {
        return Clock.system(ZoneId.of(properties.getZoneId()));
    }

    @Bean
    RestClient identityRestClient(AppointmentProperties properties) {
        var factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build());
        factory.setReadTimeout(Duration.ofSeconds(3));
        return RestClient.builder()
                .baseUrl(properties.getIdentityUrl())
                .requestFactory(factory)
                .build();
    }
}
