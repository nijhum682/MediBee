package com.medibee.appointmentqueueservice.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration settings for appointment scheduling and Identity service integration.
 */
@ConfigurationProperties(prefix = "medibee.appointments")
public class AppointmentProperties {

    private String zoneId = "Asia/Dhaka";
    private int defaultSlotMinutes = 15;
    private int maxAdvanceDays = 30;
    private String identityUrl = "http://localhost:8081";
    private boolean localDemoData = false;
    private int queuePollSeconds = 10;

    public String getZoneId() {
        return zoneId;
    }

    public void setZoneId(String zoneId) {
        this.zoneId = zoneId;
    }

    public int getDefaultSlotMinutes() {
        return defaultSlotMinutes;
    }

    public void setDefaultSlotMinutes(int defaultSlotMinutes) {
        this.defaultSlotMinutes = defaultSlotMinutes;
    }

    public int getMaxAdvanceDays() {
        return maxAdvanceDays;
    }

    public void setMaxAdvanceDays(int maxAdvanceDays) {
        this.maxAdvanceDays = maxAdvanceDays;
    }

    public String getIdentityUrl() {
        return identityUrl;
    }

    public void setIdentityUrl(String identityUrl) {
        this.identityUrl = identityUrl;
    }

    public boolean isLocalDemoData() {
        return localDemoData;
    }

    public void setLocalDemoData(boolean localDemoData) {
        this.localDemoData = localDemoData;
    }

    public int getQueuePollSeconds() {
        return queuePollSeconds;
    }

    public void setQueuePollSeconds(int queuePollSeconds) {
        this.queuePollSeconds = queuePollSeconds;
    }
}
