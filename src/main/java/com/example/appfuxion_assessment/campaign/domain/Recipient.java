package com.example.appfuxion_assessment.campaign.domain;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(
        name = "recipients",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_recipients_campaign_recipient",
                columnNames = {"campaign_id", "recipient_id"}
        )
)
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Recipient {

    @Id
    @Column(length = 36)
    private String id;

    @Column(name = "campaign_id", nullable = false, length = 36)
    private String campaignId;

    @Column(name = "tenant_id", nullable = false, length = 36)
    private String tenantId;

    @Column(name = "recipient_id", nullable = false)
    private String recipientId;

    @Column(length = 320)
    private String email;

    @Column(length = 30)
    private String phone;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.id == null) {
            this.id = UUID.randomUUID().toString();
        }
        this.createdAt = LocalDateTime.now();
    }
}
