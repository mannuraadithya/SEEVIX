
package com.seevix.backend.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AIClassificationResponse(
        boolean success,
        String input,
        Analysis analysis
) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Analysis(
            String category,
            String issue_type,
            String suggested_priority,
            String department,
            double confidence,
            String analysis_type
    ) {}
}
