package com.health.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.Map;

public class EventRequest {
    
    @NotBlank(message = "User ID is required")
    private String userId;
    
    @NotBlank(message = "Patient ID is required")
    private String patientId;
    
    @NotNull(message = "Event type is required")
    private HealthEvent.EventType eventType;
    
    private String prescriptionId;
    private String prescriptionDetails;
    private Map<String, Object> metadata;
    
    public EventRequest() {}
    
    public String getUserId() {
        return userId;
    }
    
    public void setUserId(String userId) {
        this.userId = userId;
    }
    
    public String getPatientId() {
        return patientId;
    }
    
    public void setPatientId(String patientId) {
        this.patientId = patientId;
    }
    
    public HealthEvent.EventType getEventType() {
        return eventType;
    }
    
    public void setEventType(HealthEvent.EventType eventType) {
        this.eventType = eventType;
    }
    
    public String getPrescriptionId() {
        return prescriptionId;
    }
    
    public void setPrescriptionId(String prescriptionId) {
        this.prescriptionId = prescriptionId;
    }
    
    public String getPrescriptionDetails() {
        return prescriptionDetails;
    }
    
    public void setPrescriptionDetails(String prescriptionDetails) {
        this.prescriptionDetails = prescriptionDetails;
    }
    
    public Map<String, Object> getMetadata() {
        return metadata;
    }
    
    public void setMetadata(Map<String, Object> metadata) {
        this.metadata = metadata;
    }
}

