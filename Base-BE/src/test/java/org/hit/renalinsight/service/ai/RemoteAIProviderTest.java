package org.hit.renalinsight.service.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.hit.renalinsight.domain.dto.request.PredictionRequest;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.web.client.MockServerRestTemplateCustomizer;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class RemoteAIProviderTest {
    private final ObjectMapper json = new ObjectMapper();

    @Test void sendsThirteenClinicalFieldsAndReadsOneLabel() throws Exception {
        var customizer = new MockServerRestTemplateCustomizer();
        var client = new RemoteAIProvider(new RestTemplateBuilder(customizer),
            "http://ai.test", "test-key", "/predict", 300, 1500);
        var server = customizer.getServer();
        server.expect(requestTo("http://ai.test/predict"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(header("Authorization", "Bearer test-key"))
            .andExpect(content().json("""
                {"bp":80,"sg":1.020,"al":0,"su":0,"rbc":"normal","bu":36,"sc":1.1,
                 "sod":138,"pot":4.2,"hemo":14.6,"wc":7800,"rc":5.1,"htn":"no"}
                """, true))
            .andRespond(withSuccess("{\"outcome\":\"NORMAL\"}", MediaType.APPLICATION_JSON));
        var request = json.readValue("""
            {"patientId":123,"age":48,"bp":80,"sg":1.020,"al":0,"su":0,"rbc":"normal","bu":36,
             "sc":1.1,"sod":138,"pot":4.2,"hemo":14.6,"wbcc":7800,"rbcc":5.1,"htn":"no"}
            """, PredictionRequest.class);
        assertEquals("NORMAL", client.predict(request).outcome());
        server.verify();
    }

    @Test void invalidAiLabelBecomesControlledFailure() throws Exception {
        var customizer = new MockServerRestTemplateCustomizer();
        var client = new RemoteAIProvider(new RestTemplateBuilder(customizer),
            "http://ai.test", "", "/predict", 300, 1500);
        customizer.getServer().expect(requestTo("http://ai.test/predict"))
            .andRespond(withSuccess("{\"outcome\":\"UNKNOWN\"}", MediaType.APPLICATION_JSON));
        var request = json.readValue("{}", PredictionRequest.class);
        assertThrows(AIProviderException.class, () -> client.predict(request));
        customizer.getServer().verify();
    }
}
