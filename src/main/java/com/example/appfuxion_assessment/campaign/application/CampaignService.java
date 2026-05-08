package com.example.appfuxion_assessment.campaign.application;

import com.example.appfuxion_assessment.campaign.application.dto.CampaignResponse;
import com.example.appfuxion_assessment.campaign.application.dto.CreateCampaignRequest;
import com.example.appfuxion_assessment.campaign.domain.*;
import com.example.appfuxion_assessment.common.exception.ResourceNotFoundException;
import com.example.appfuxion_assessment.notification.domain.NotificationJob;
import com.example.appfuxion_assessment.notification.domain.NotificationJobRepo;
import com.example.appfuxion_assessment.notification.domain.NotificationStatus;
import com.example.appfuxion_assessment.tenant.TenantRepo;
import com.example.appfuxion_assessment.worker.CampaignWorker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class CampaignService {

    private static final int BATCH_SIZE = 500;

    private final CampaignRepo campaignRepo;
    private final TenantRepo tenantRepo;
    private final RecipientRepo recipientRepo;
    private final NotificationJobRepo notificationRepo;
    private final CsvParser csvParser;
    private final CampaignWorker campaignWorker;

    public Page<CampaignResponse> getCampaigns(
            String tenantId,
            String status,
            String channel,
            String search,
            int page,
            int size) {
        CampaignStatus statusEnum = (status != null) ? CampaignStatus.valueOf(status) : null;

        Channel channelEnum = (channel != null && !channel.isBlank()) ? Channel.valueOf(channel.toUpperCase()) : null;

        Pageable pageable = PageRequest.of(
                page,
                Math.min(size, 100),
                Sort.by("createdAt").descending());

        return campaignRepo
                .search(tenantId, statusEnum, channelEnum, search, pageable)
                .map(CampaignResponse::from);
    }

    public CampaignResponse getCampaign(String tenantId, String campaignId) {
        Campaign campaign =
                campaignRepo.findByIdAndTenantId(campaignId, tenantId)
                        .orElseThrow(() -> new ResourceNotFoundException("Campaign id " + campaignId + " not found for tenant " + tenantId));

        return CampaignResponse.from(campaign);
    }

    @Transactional
    public CampaignResponse createCampaign(CreateCampaignRequest request) {
        log.info("create campaign name = {}, channel = {}, tenantId = {}",
                request.getName(), request.getChannel(), request.getTenantId());

        tenantRepo.findById(request.getTenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Tenant id " + request.getTenantId() + " not found"));

        List<CsvParser.CsvRow> rows = csvParser.parseCsv(request.getFile());

        Campaign campaign = Campaign.builder()
                .tenantId(request.getTenantId())
                .name(request.getName())
                .channel(request.getChannel())
                .messageTemplate(request.getMessageTemplate())
                .status(CampaignStatus.PENDING)
                .totalRecipients(rows.size())
                .scheduledAt(request.getScheduledAt())
                .build();

        campaignRepo.save(campaign);

        List<Recipient> recipientList = new ArrayList<>(BATCH_SIZE);
        List<NotificationJob>  notificationJobList = new ArrayList<>(BATCH_SIZE);

        for (CsvParser.CsvRow row : rows) {
            Recipient recipient = Recipient.builder()
                    .campaignId(campaign.getId())
                    .tenantId(request.getTenantId())
                    .recipientId(row.recipientId())
                    .email(row.email())
                    .phone(row.phone())
                    .build();

            recipientList.add(recipient);

            if (recipientList.size() == BATCH_SIZE) {
                saveNotificationJob(recipientList, notificationJobList, campaign);
            }
        }

        if (!recipientList.isEmpty()) {
            saveNotificationJob(recipientList, notificationJobList, campaign);
        }

        log.info("create campaign id = {}, tenantId = {}", campaign.getId(), request.getTenantId());

        campaignWorker.process(campaign.getId());

        return CampaignResponse.from(campaign);
    }

    private void saveNotificationJob(
            List<Recipient> recipientList,
            List<NotificationJob> notificationJobList,
            Campaign campaign) {

        List<Recipient> savedRecipients = recipientRepo.saveAll(recipientList);

        for (Recipient recipient : savedRecipients) {
            String idempotencyKey = campaign.getId() + ":" + recipient.getRecipientId() + ":" + campaign.getChannel().name();

            notificationJobList.add(
                    NotificationJob.builder()
                            .campaignId(campaign.getId())
                            .tenantId(campaign.getTenantId())
                            .recipientId(recipient.getId())
                            .channel(campaign.getChannel())
                            .status(NotificationStatus.PENDING)
                            .idempotencyKey(idempotencyKey)
                            .build()
            );
        }

        notificationRepo.saveAll(notificationJobList);
        recipientList.clear();
        notificationJobList.clear();

    }

    @Transactional
    public int retryFailure(String tenantId, String campaignId) {
        Campaign campaign = campaignRepo.findByIdAndTenantId(campaignId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Campaign id " + campaignId + " not found for tenant " + tenantId));

        List<NotificationJob> failedList =
                notificationRepo.findByCampaignIdAndStatus(campaignId, NotificationStatus.FAILED);

        if (failedList.isEmpty()) {
            log.info("no failed job for campaign id = {}", campaignId);
        }

        failedList.forEach(
                notificationJob -> {
                    notificationJob.setStatus(NotificationStatus.PENDING);
                }
        );

        notificationRepo.saveAll(failedList);

        campaign.setStatus(CampaignStatus.PENDING);
        campaignRepo.save(campaign);

        log.info("Queued {} failed jobs for retry campaignId={}", failedList.size(), campaignId);

        campaignWorker.process(campaignId);

        return failedList.size();
    }





















}
