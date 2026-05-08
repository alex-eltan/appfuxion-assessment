package com.example.appfuxion_assessment.campaign.domain;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CampaignRepo extends JpaRepository<Campaign, String> {

    Optional<Campaign> findByIdAndTenantId(String id, String tenantId);

    @Query("SELECT c FROM Campaign c " +
            "WHERE c.tenantId = :tenantId " +
            "AND (:status IS NULL OR c.status = :status) " +
            "AND (:channel IS NULL OR c.channel = :channel) " +
            "AND (:search IS NULL OR LOWER(c.name) LIKE LOWER(CONCAT('%', :search, '%')))")
    Page<Campaign> search(
            @Param("tenantId") String tenantId,
            @Param("status") CampaignStatus status,
            @Param("channel") Channel channel,
            @Param("search") String search,
            Pageable pageable
    );
}
