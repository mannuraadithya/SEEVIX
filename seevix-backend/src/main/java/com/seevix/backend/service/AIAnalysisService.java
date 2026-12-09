
package com.seevix.backend.service;

import com.seevix.backend.dto.AIClassificationResponse;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.Map;

@Service
public class AIAnalysisService {

    private final RestClient restClient;

    public AIAnalysisService(
            RestClient.Builder builder,
            @Value("${seevix.ai.base-url}") String aiBaseUrl
    ) {
        this.restClient = builder
                .baseUrl(aiBaseUrl)
                .build();
    }

    public AIClassificationResponse analyseComplaint(
            String description
    ) {

        return restClient.post()
                .uri("/ai/classify")
                .body(Map.of("description", description))
                .retrieve()
                .body(AIClassificationResponse.class);
    }
}
