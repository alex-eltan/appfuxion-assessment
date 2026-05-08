package com.example.appfuxion_assessment.worker;

import com.example.appfuxion_assessment.campaign.domain.Campaign;
import com.example.appfuxion_assessment.campaign.domain.CampaignRepo;
import com.example.appfuxion_assessment.notification.application.NotificationJobService;
import com.example.appfuxion_assessment.notification.domain.NotificationJob;
import com.example.appfuxion_assessment.notification.domain.NotificationJobRepo;
import com.example.appfuxion_assessment.notification.domain.NotificationStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class CampaignWorker {

    private static final int BATCH_SIZE = 100;

    private final CampaignRepo campaignRepo;
    private final NotificationJobRepo notificationJobRepo;
    private final NotificationJobService notificationJobService;

    @Async("notificationExecutor")
    @Transactional
    public void process(String campaignId) {
        log.info("Starting processing of campaign {}", campaignId);

        Campaign campaign = campaignRepo.findById(campaignId).orElse(null);
        if (campaign == null) {
            log.error("Campaign {} not found", campaignId);
            return;
        }

        if (!campaign.isReadyToRun()) {
            log.error("Campaign {} is not ready to run, scheduledAt {}"
                    , campaignId, campaign.getScheduledAt());
            return;
        }

        campaign.markRunning();
        campaignRepo.save(campaign);

        int totalProcessed = 0;
        int totalSent = 0;
        int totalFailed = 0;

        try {
            List<NotificationJob> batch;

            do {
                batch = notificationJobRepo.findByCampaignIdAndStatus(
                        campaignId,
                        NotificationStatus.PENDING,
                        PageRequest.of(0, BATCH_SIZE)
                );

                for (NotificationJob notificationJob : batch) {
                    notificationJobService.dispatch(notificationJob);
                    totalProcessed++;

                    NotificationJob updated = notificationJobRepo.findById(notificationJob.getId()).orElse(null);
                    if (updated.getStatus() ==  NotificationStatus.SENT) {
                        totalSent++;
                    }

                    if (updated.getStatus() ==  NotificationStatus.FAILED) {
                        totalFailed++;
                    }
                }

            } while (!batch.isEmpty());

            campaign.markCompleted();
            campaignRepo.save(campaign);

            log.info("Campaign {} processed successfully, sent: {}, failed: {}, total: {}",
                    campaignId, totalSent, totalFailed, totalProcessed);

        } catch (Exception e) {
            log.error("Error processing campaign {}", campaignId, e);

            campaign.markFailed();
            campaignRepo.save(campaign);
        }
    }
}
