package com.featureflags.server.flag;

import com.featureflags.server.project.Environment;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.MapKeyEnumerated;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

@Entity
@Table(name = "flags", uniqueConstraints = @UniqueConstraint(name = Flag.UNIQUE_PROJECT_KEY, columnNames = {"project_id", "key"}))
public class Flag {

    static final String UNIQUE_PROJECT_KEY = "uq_flags_project_key";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long projectId;

    @Column(nullable = false, length = 100)
    private String key;

    private String description;

    @ElementCollection
    @CollectionTable(name = "flag_configs", joinColumns = @JoinColumn(name = "flag_id"))
    @MapKeyEnumerated(EnumType.STRING)
    @MapKeyColumn(name = "environment", length = 10)
    private Map<Environment, FlagConfig> configs = new HashMap<>();

    @Generated
    @Column(nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    @Generated(event = {EventType.INSERT, EventType.UPDATE})
    @Column(nullable = false, insertable = false, updatable = false)
    private Instant updatedAt;

    protected Flag() {}

    public Flag(Long projectId, String key, String description) {
        this.projectId = projectId;
        this.key = key;
        this.description = description;

        for (Environment environment : Environment.values()) {
            configs.put(environment, new FlagConfig(false));
        }
    }

    public Long getId() {
        return id;
    }

    public Long getProjectId() {
        return projectId;
    }

    public String getKey() {
        return key;
    }

    public String getDescription() {
        return description;
    }

    public Map<Environment, FlagConfig> getConfigs() {
        return configs;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
