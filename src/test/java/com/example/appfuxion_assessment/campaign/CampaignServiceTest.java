package com.example.appfuxion_assessment.campaign;

import com.example.appfuxion_assessment.campaign.application.CampaignService;
import com.example.appfuxion_assessment.campaign.application.CsvParser;
import com.example.appfuxion_assessment.campaign.application.dto.CampaignResponse;
import com.example.appfuxion_assessment.campaign.application.dto.CreateCampaignRequest;
import com.example.appfuxion_assessment.campaign.domain.*;
import com.example.appfuxion_assessment.common.exception.ResourceNotFoundException;
import com.example.appfuxion_assessment.notification.domain.NotificationJob;
import com.example.appfuxion_assessment.notification.domain.NotificationJobRepo;
import com.example.appfuxion_assessment.notification.domain.NotificationStatus;
import com.example.appfuxion_assessment.tenant.Tenant;
import com.example.appfuxion_assessment.tenant.TenantRepo;
import com.example.appfuxion_assessment.worker.CampaignWorker;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.shadow.com.univocity.parsers.csv.Csv;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class CampaignServiceTest {

    @Mock
    CampaignRepo campaignRepo;

    @Mock
    RecipientRepo recipientRepo;

    @Mock
    NotificationJobRepo notificationJobRepo;

    @Mock
    TenantRepo tenantRepo;

    @Mock
    CsvParser csvParser;

    @Mock
    CampaignWorker campaignWorker;

    @InjectMocks
    CampaignService campaignService;

    static final String TENANT_ID   = "11111111-1111-1111-1111-111111111111";
    static final String CAMPAIGN_ID = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa";

    Tenant tenant;
    Campaign campaign;

    @BeforeEach
    void setup() {
        tenant = Tenant.builder()
                .id(TENANT_ID)
                .name("Test Tenant")
                .build();

        campaign = Campaign.builder()
                .id(CAMPAIGN_ID)
                .tenantId(TENANT_ID)
                .name("Test Campaign")
                .channel(Channel.EMAIL)
                .messageTemplate("Test Message")
                .status(CampaignStatus.PENDING)
                .totalRecipients(2)
                .build();
    }

    @Test
    void createCampaignSuccess() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "r.csv", "text/csv",
                "recipientId,email,phone\nR001,a@b.com,\nR002,c@d.com,\n".getBytes());

        CreateCampaignRequest request = new CreateCampaignRequest();
        request.setTenantId(TENANT_ID);
        request.setName("Test Campaign");
        request.setChannel(Channel.EMAIL);
        request.setMessageTemplate("Hello!");
        request.setFile(file);

        List<CsvParser.CsvRow> rows = List.of(
                new CsvParser.CsvRow("R001", "a@b.com", null),
                new CsvParser.CsvRow("R002", "c@d.com", null));

        when(tenantRepo.findById(TENANT_ID)).thenReturn(Optional.of(tenant));
        when(csvParser.parseCsv(file)).thenReturn(rows);
        when(campaignRepo.save(any())).thenAnswer(i -> {
            Campaign campaign = i.getArgument(0);
            try {
                var f = Campaign.class.getDeclaredField("id");
                f.setAccessible(true);
                f.set(campaign, CAMPAIGN_ID);
            } catch (Exception e) {}

            return campaign;
        });
        when(recipientRepo.saveAll(any())).thenAnswer(inv -> {
            List<Recipient> list = inv.getArgument(0);
            list.forEach(r -> {
                try {
                    var f = Recipient.class.getDeclaredField("id");
                    f.setAccessible(true);
                    f.set(r, java.util.UUID.randomUUID().toString());
                } catch (Exception ignored) {}
            });
            return list;
        });
        when(notificationJobRepo.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));
        doNothing().when(campaignWorker).process(any());

        CampaignResponse response = campaignService.createCampaign(request);

        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(CAMPAIGN_ID);
        verify(campaignRepo).save(any(Campaign.class));
        verify(campaignWorker).process(CAMPAIGN_ID);
    }

    @Test
    void createCampaignTenantNotFound() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "r.csv", "text/csv", "content".getBytes());
        CreateCampaignRequest request = new CreateCampaignRequest();
        request.setTenantId("bad-tenant");
        request.setFile(file);

        when(tenantRepo.findById("bad-tenant")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> campaignService.createCampaign(request))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Tenant id bad-tenant not found");
    }

    @Test
    void getCampaignNotFound() {
        when(campaignRepo.findByIdAndTenantId(CAMPAIGN_ID, TENANT_ID))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> campaignService.getCampaign(TENANT_ID, CAMPAIGN_ID))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void retryFailuresSuccess() {
        NotificationJob failedJob = NotificationJob.builder()
                .id("job-1").campaignId(CAMPAIGN_ID).tenantId(TENANT_ID)
                .recipientId("r-1").channel(Channel.EMAIL)
                .status(NotificationStatus.FAILED)
                .idempotencyKey("key-1").build();

        when(campaignRepo.findByIdAndTenantId(CAMPAIGN_ID, TENANT_ID))
                .thenReturn(Optional.of(campaign));
        when(notificationJobRepo.findByCampaignIdAndStatus(CAMPAIGN_ID, NotificationStatus.FAILED))
                .thenReturn(List.of(failedJob));
        when(notificationJobRepo.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));
        when(campaignRepo.save(any())).thenReturn(campaign);
        doNothing().when(campaignWorker).process(any());

        int count = campaignService.retryFailure(TENANT_ID, CAMPAIGN_ID);

        assertThat(count).isEqualTo(1);
        assertThat(failedJob.getStatus()).isEqualTo(NotificationStatus.PENDING);
        assertThat(failedJob.getErrorMessage()).isNull();
        verify(campaignWorker).process(CAMPAIGN_ID);
    }
}
