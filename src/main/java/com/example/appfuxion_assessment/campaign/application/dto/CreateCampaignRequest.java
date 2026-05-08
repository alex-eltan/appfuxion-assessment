package com.example.appfuxion_assessment.campaign.application.dto;

import com.example.appfuxion_assessment.campaign.domain.Channel;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;

@Data
public class CreateCampaignRequest {

    @NotBlank(message = "tenantId is required")
    private String tenantId;

    @NotBlank(message = "name is required")
    private String name;

    @NotNull(message = "channel is required (EMAIL, SMS, PUSH)")
    private Channel channel;

    @NotBlank(message = "messageTemplate is required")
    private String messageTemplate;

    @NotNull(message = "CSV file is required")
    private MultipartFile file;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime scheduledAt;

}
