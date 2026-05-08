package com.example.appfuxion_assessment.notification.application;

import com.example.appfuxion_assessment.campaign.domain.Campaign;
import com.example.appfuxion_assessment.campaign.domain.CampaignRepo;
import com.example.appfuxion_assessment.campaign.domain.Recipient;
import com.example.appfuxion_assessment.campaign.domain.RecipientRepo;
import com.example.appfuxion_assessment.notification.domain.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationJobService {

    private final NotificationJobRepo notificationJobRepo;
    private final DeliveryLogRepo deliveryLogRepo;
    private final RecipientRepo recipientRepo;
    private final CampaignRepo campaignRepo;
    private final ChannelRateLimiter rateLimiter;

    @Value("${notification.provider.failure-rate:0.20}")
    private double failureRate;

    @Value("${notification.provider.min-latency-ms:50}")
    private int minLatencyMs;

    @Value("${notification.provider.max-latency-ms:200}")
    private int maxLatencyMs;

    @Transactional
    public void dispatch(NotificationJob notificationJob) {
        if (notificationJob.getStatus() == NotificationStatus.SENT) {
            log.info("Notification job has been sent and skipped.. jobId: {}, key: {}", notificationJob.getId(), notificationJob.getIdempotencyKey());
            return;
        }

        notificationJob.setStatus(NotificationStatus.PROCESSING);

        notificationJobRepo.save(notificationJob);

        Recipient recipient = recipientRepo.findById(notificationJob.getRecipientId())
                .orElseThrow(() -> new IllegalStateException("recipient not found: " + notificationJob.getRecipientId()));

        Campaign campaign = campaignRepo.findById(notificationJob.getCampaignId())
                .orElseThrow(() -> new IllegalStateException("campaign not found: " + notificationJob.getCampaignId()));

        try {
            rateLimiter.acquire(notificationJob.getChannel());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();

            log.error("rate limiter interrupted jobId: {}, key: {}", notificationJob.getId(), notificationJob.getIdempotencyKey());

            notificationJob.setStatus(NotificationStatus.PENDING);

            notificationJobRepo.save(notificationJob);

            return;
        }

        long start = System.currentTimeMillis();

        try {
            simulateProviderCall(notificationJob, recipient);

            long latency = System.currentTimeMillis() - start;

            String providerId = notificationJob.getChannel() + "-" +
                    UUID.randomUUID().toString().substring(0, 8).toUpperCase();

            notificationJob.setStatus(NotificationStatus.SENT);
            notificationJob.setErrorMessage(null);

            notificationJobRepo.save(notificationJob);

            writeLog(notificationJob, "SENT", providerId, null, null, latency);

            campaign.incrementSent();
            campaignRepo.save(campaign);

            log.info("sent jobId: {}, channel: {}, latencyMs: {}",
                    notificationJob.getId(), notificationJob.getChannel(), latency);

        } catch (ProviderSimulationException e) {
            long latency = System.currentTimeMillis() - start;

            notificationJob.setStatus(NotificationStatus.FAILED);
            notificationJob.setErrorMessage(e.getMessage());

            notificationJobRepo.save(notificationJob);

            writeLog(notificationJob, "FAILED", null, e.getErrorCode(), e.getMessage(), latency);

            campaign.incrementFailed();
            campaignRepo.save(campaign);

            log.info("failed jobId: {}, channel: {}, error: {}",
                    notificationJob.getId(), notificationJob.getChannel(), latency);
        }

    }

    private void simulateProviderCall(NotificationJob notificationJob, Recipient recipient) {
        int delay = ThreadLocalRandom.current().nextInt(minLatencyMs, maxLatencyMs + 1);

        try {
            Thread.sleep(delay);
        } catch (Exception e) {
            Thread.currentThread().interrupt();
        }

        if (ThreadLocalRandom.current().nextDouble() < failureRate) {
            String[] errorCodes = {
                    "PROVIDER_TIMEOUT",
                    "INVALID_DESTINATION",
                    "RATE_LIMIT_HIT",
                    "NETWORK_ERROR"
            };

            String errorCode = errorCodes[ThreadLocalRandom.current().nextInt(errorCodes.length)];

            throw new ProviderSimulationException(errorCode, "Provider rejected: " + errorCode);
        }

        log.info("Provider {} simulated send to recipient {} campaignId {}",
                notificationJob.getChannel(), notificationJob.getRecipientId(), notificationJob.getCampaignId());
    }

    private void writeLog(
            NotificationJob notificationJob, String status, String providerId,
            String errorCode, String errorMessage, long latencyMs) {

        deliveryLogRepo.save(DeliveryLog.builder()
                .notificationJobId(notificationJob.getId())
                .tenantId(notificationJob.getTenantId())
                .status(status)
                .providerMessageId(providerId)
                .errorCode(errorCode)
                .errorMessage(errorMessage)
                .latencyMs(latencyMs)
                .build());
    }

    static class ProviderSimulationException extends RuntimeException {
        private final String errorCode;

        ProviderSimulationException(String errorCode, String message) {
            super(message);
            this.errorCode = errorCode;
        }

        String getErrorCode() {
            return errorCode;
        }
    }

}
