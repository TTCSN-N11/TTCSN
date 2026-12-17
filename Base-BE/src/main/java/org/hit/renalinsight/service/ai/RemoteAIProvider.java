package org.hit.renalinsight.service.ai;

import org.hit.renalinsight.domain.dto.request.PredictionRequest;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

@Component
public class RemoteAIProvider implements AIProvider {
    private final String path; private final String baseUrl; private final String apiKey; private final RestTemplate client;
    public RemoteAIProvider(RestTemplateBuilder builder,
        @Value("${application.ai.base-url:}") String baseUrl,
        @Value("${application.ai.api-key:}") String apiKey,
        @Value("${application.ai.path:/predict}") String path,
        @Value("${application.ai.connect-timeout-ms:300}") long connectTimeout,
        @Value("${application.ai.read-timeout-ms:1500}") long readTimeout) {
        this.baseUrl = baseUrl == null ? "" : baseUrl.replaceAll("/+$", ""); this.apiKey = apiKey; this.path=path.startsWith("/")?path:"/"+path;
        this.client = builder.setConnectTimeout(Duration.ofMillis(connectTimeout)).setReadTimeout(Duration.ofMillis(readTimeout)).build();
    }

    @Override public AiPrediction predict(PredictionRequest request) {
        if (baseUrl.isBlank()) throw new AIProviderException("AI_API_URL is not configured");
        HttpHeaders headers = new HttpHeaders(); headers.setContentType(MediaType.APPLICATION_JSON);
        if (apiKey != null && !apiKey.isBlank()) headers.setBearerAuth(apiKey);
        try {
            var features = request.clinicalFeatures();
            ResponseEntity<AiPrediction> response = client.exchange(baseUrl + path, HttpMethod.POST, new HttpEntity<>(features, headers), AiPrediction.class);
            if (response.getBody() == null) throw new AIProviderException("AI API returned an empty response");
            return response.getBody();
        } catch (RestClientException exception) { throw new AIProviderException("AI API is unavailable", exception); }
    }
}
