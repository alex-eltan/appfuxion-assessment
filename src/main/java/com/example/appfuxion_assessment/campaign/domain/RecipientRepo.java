package com.example.appfuxion_assessment.campaign.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface RecipientRepo extends JpaRepository<Recipient, String> {

    long countByCampaignId(String campaignId);
}
