package com.example.appfuxion_assessment.campaign.api;

import com.example.appfuxion_assessment.campaign.application.CampaignService;
import com.example.appfuxion_assessment.campaign.application.dto.CampaignResponse;
import com.example.appfuxion_assessment.campaign.application.dto.CreateCampaignRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/campaigns")
@RequiredArgsConstructor
@Slf4j
public class CampaignController {

    private final CampaignService campaignService;

    @GetMapping
    public ResponseEntity<Page<CampaignResponse>> getCampaigns(
            @RequestParam String tenantId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String channel,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        Page<CampaignResponse> result = campaignService.getCampaigns(tenantId, status, channel, search, page, size);

        return ResponseEntity.ok(result);
    }

    @GetMapping("/{id}")
    public ResponseEntity<CampaignResponse> getCampaign(
            @PathVariable String id,
            @RequestParam String tenantId) {

        CampaignResponse result = campaignService.getCampaign(tenantId, id);

        return ResponseEntity.ok(result);
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<CampaignResponse> createCampaign(
            @Valid @ModelAttribute CreateCampaignRequest request) {
        CampaignResponse result = campaignService.createCampaign(request);

        return ResponseEntity.status(HttpStatus.ACCEPTED).body(result);
    }

    @PostMapping("/{id}/retry-failures")
    public ResponseEntity<Map<String, Object>> retryFailure(
            @PathVariable String id,
            @RequestParam String tenantId) {

        int queue = campaignService.retryFailure(tenantId, id);

        return ResponseEntity.accepted().body(Map.of(
                "campaignId", id,
                "queue", queue,
                "message", "Queued " + queue + " failed jobs for retry"
        ));
    }
}
