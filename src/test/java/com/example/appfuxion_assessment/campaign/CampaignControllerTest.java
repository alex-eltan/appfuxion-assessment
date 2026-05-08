package com.example.appfuxion_assessment.campaign;

import com.example.appfuxion_assessment.campaign.application.CampaignService;
import com.example.appfuxion_assessment.campaign.application.dto.CampaignResponse;
import com.example.appfuxion_assessment.common.exception.GlobalExceptionHandler;
import com.example.appfuxion_assessment.common.exception.ResourceNotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;

import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest
@Import(GlobalExceptionHandler.class)
public class CampaignControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    CampaignService campaignService;

    static final String TENANT_ID   = "11111111-1111-1111-1111-111111111111";
    static final String CAMPAIGN_ID = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa";

    CampaignResponse sampleResponse() {
        return CampaignResponse.builder()
                .id(CAMPAIGN_ID)
                .tenantId(TENANT_ID)
                .name("Test Campaign")
                .channel("EMAIL")
                .status("PENDING")
                .totalRecipients(100)
                .sentCount(0)
                .failedCount(0)
                .deliveryRate(0.0)
                .createdAt(LocalDateTime.now())
                .build();
    }

    @Test
    void createCampaign() throws Exception {
        when(campaignService.createCampaign(any())).thenReturn(sampleResponse());

        MockMultipartFile file =
                new MockMultipartFile(
                        "file",
                        "test.csv",
                        "text/csv",
                        "recipientId,email,phone\nR001,a@a.com,\n".getBytes());

        mockMvc.perform(multipart("/campaigns")
                        .file(file)
                        .param("tenantId", TENANT_ID)
                        .param("name", "test")
                        .param("channel", "EMAIL")
                        .param("messageTemplate", "TEST MESSAGE")
                        .contentType(MediaType.MULTIPART_FORM_DATA))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.id").value(CAMPAIGN_ID))
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void getCampaignReturnList() throws Exception {
        when(campaignService.getCampaigns(eq(TENANT_ID), any(), any(), any(), anyInt(), anyInt()))
                .thenReturn(new PageImpl<>(List.of(sampleResponse())));

        mockMvc.perform(get("/campaigns")
                        .param("tenantId", TENANT_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(CAMPAIGN_ID))
                .andExpect(jsonPath(".totalElements").value(1));

    }

    @Test
    void getCampaignReturn200() throws Exception {
        when(campaignService.getCampaign(TENANT_ID, CAMPAIGN_ID)).thenReturn(sampleResponse());

        mockMvc.perform(get("/campaigns/{id}", CAMPAIGN_ID)
                        .param("tenantId", TENANT_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(CAMPAIGN_ID));
    }

    @Test
    void getCampaignReturn404() throws Exception {
        when(campaignService.getCampaign(TENANT_ID, CAMPAIGN_ID))
                .thenThrow(new ResourceNotFoundException("Campaign not found"));

        mockMvc.perform(get("/campaigns/{id}", CAMPAIGN_ID)
                        .param("tenantId", TENANT_ID))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void retryFailureReturn202() throws Exception {
        when(campaignService.retryFailure(TENANT_ID, CAMPAIGN_ID)).thenReturn(5);

        mockMvc.perform(post("/campaigns/{id}/retry-failures", CAMPAIGN_ID)
                        .param("tenantId", TENANT_ID))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.queue").value(5));
    }
}
