package com.example.appfuxion_assessment.notification.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface DeliveryLogRepo extends JpaRepository<DeliveryLog, String> {
}
