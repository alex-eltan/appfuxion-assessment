package com.example.appfuxion_assessment.notification.domain;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface NotificationJobRepo extends JpaRepository<NotificationJob, String> {

    List<NotificationJob> findByCampaignIdAndStatus(String campaignId, NotificationStatus status);

    long countByCampaignIdAndStatus(String campaignId, NotificationStatus status);

    List<NotificationJob> findByCampaignIdAndStatus(String campaignId, NotificationStatus status, Pageable pageable);
}
