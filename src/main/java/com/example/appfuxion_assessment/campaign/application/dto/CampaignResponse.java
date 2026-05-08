package com.example.appfuxion_assessment.campaign.application.dto;

import com.example.appfuxion_assessment.campaign.domain.Campaign;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class CampaignResponse {

    private String id;
    private String tenantId;
    private String name;
    private String channel;
    private String status;
    private int totalRecipients;
    private int sentCount;
    private int failedCount;
    private double deliveryRate;
    private LocalDateTime scheduledAt;
    private LocalDateTime startAt;
    private LocalDateTime completedAt;
    private LocalDateTime createdAt;

    public static CampaignResponse from(Campaign campaign) {
        return CampaignResponse.builder()
                .id(campaign.getId())
                .tenantId(campaign.getTenantId())
                .name(campaign.getName())
                .channel(campaign.getChannel().name())
                .status(campaign.getStatus().name())
                .totalRecipients(campaign.getTotalRecipients())
                .sentCount(campaign.getSentCount())
                .failedCount(campaign.getFailedCount())
                .deliveryRate(campaign.deliveryRate())
                .scheduledAt(campaign.getScheduledAt())
                .startAt(campaign.getStartedAt())
                .completedAt(campaign.getCompletedAt())
                .createdAt(campaign.getCreatedAt())
                .build();
    }
}
