package com.health.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.ObjectMapper;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbBean;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbPartitionKey;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbSortKey;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * Health Event – DynamoDB-safe bean.
 * Only primitive / String fields are exposed as DynamoDB attributes.
 * metadata is stored as metadataJson (String) to avoid Map<?,?> type-erasure issues.
 * timestamp is stored as timestampStr (String) to avoid LocalDateTime converter issues.
 */
@DynamoDbBean
public class HealthEvent {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    // ── DynamoDB-stored fields (all String / enum-as-String) ────────────────
    private String userId;
    private String eventId;
    private EventType eventType;
    private String patientId;
    private String prescriptionId;
    private String metadataJson;   // JSON-encoded Map<String,Object>
    private String timestampStr;   // ISO-8601 LocalDateTime
    private String data;

    public HealthEvent() {}

    @DynamoDbPartitionKey
    public String getUserId() { return userId; }
    public void setUserId(String v) { userId = v; }

    @DynamoDbSortKey
    public String getEventId() { return eventId; }
    public void setEventId(String v) { eventId = v; }

    public EventType getEventType() { return eventType; }
    public void setEventType(EventType v) { eventType = v; }

    public String getPatientId() { return patientId; }
    public void setPatientId(String v) { patientId = v; }

    public String getPrescriptionId() { return prescriptionId; }
    public void setPrescriptionId(String v) { prescriptionId = v; }

    public String getMetadataJson() { return metadataJson; }
    public void setMetadataJson(String v) { metadataJson = v; }

    public String getTimestampStr() { return timestampStr; }
    public void setTimestampStr(String v) { timestampStr = v; }

    public String getData() { return data; }
    public void setData(String v) { data = v; }

    // ── Convenience helpers (NOT DynamoDB properties) ──────────────────────

    /** Returns parsed metadata map; never null. */
    public Map<String, Object> metadataAsMap() {
        if (metadataJson == null || metadataJson.isBlank()) return new HashMap<>();
        try { return MAPPER.readValue(metadataJson, Map.class); }
        catch (Exception e) { return new HashMap<>(); }
    }

    /** Returns parsed timestamp; may be null if not set. */
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    public LocalDateTime timestampAsLocalDateTime() {
        if (timestampStr == null) return null;
        try { return LocalDateTime.parse(timestampStr); } catch (Exception e) { return null; }
    }

    // ── Builder ────────────────────────────────────────────────────────────

    public static Builder builder() { return new Builder(); }

    public static class Builder {
        private final HealthEvent e = new HealthEvent();

        public Builder userId(String v)          { e.userId = v; return this; }
        public Builder eventId(String v)         { e.eventId = v; return this; }
        public Builder eventType(EventType v)    { e.eventType = v; return this; }
        public Builder patientId(String v)       { e.patientId = v; return this; }
        public Builder prescriptionId(String v)  { e.prescriptionId = v; return this; }
        public Builder data(String v)            { e.data = v; return this; }

        public Builder timestamp(LocalDateTime v) {
            e.timestampStr = (v == null) ? null : v.toString();
            return this;
        }

        public Builder metadata(Map<String,Object> v) {
            if (v == null || v.isEmpty()) { e.metadataJson = null; return this; }
            try { e.metadataJson = MAPPER.writeValueAsString(v); } catch (Exception ex) { /* ignore */ }
            return this;
        }

        public HealthEvent build() { return e; }
    }

    // ── Enum ───────────────────────────────────────────────────────────────

    public enum EventType {
        USER_CREATED, USER_UPDATED,
        PRESCRIPTION_CREATED, PRESCRIPTION_UPDATED,
        METADATA_UPDATED
    }
}
