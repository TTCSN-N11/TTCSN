package org.hit.renalinsight;

import com.fasterxml.jackson.databind.*;
import org.hit.renalinsight.service.ai.*;
import org.hit.renalinsight.repository.UserRepository;
import org.hit.renalinsight.service.SystemHealthService;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.*;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.*;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.*;
import java.time.*;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.any;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties="spring.datasource.url=jdbc:h2:mem:reportalignment;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@Import(ReportAlignmentIntegrationTest.TimeConfig.class)
class ReportAlignmentIntegrationTest {
    static class MutableClock extends Clock {
        Instant now=Instant.parse("2026-12-17T00:00:00Z");
        public ZoneId getZone(){return ZoneOffset.UTC;}
        public Clock withZone(ZoneId zone){return this;}
        public Instant instant(){return now;}
    }
    @TestConfiguration static class TimeConfig {@Bean @Primary MutableClock testClock(){return new MutableClock();}}
    @Autowired MutableClock clock;
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @Autowired UserRepository users;
    @MockBean AIProvider ai;
    @MockBean SystemHealthService health;
    @BeforeEach void time(){clock.now=Instant.parse("2026-12-17T00:00:00Z");}
    private JsonNode register(String name) throws Exception {
        return json.readTree(mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(Map.of("email",name+"@test.local","password","Password123","fullName",name))))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
    }
    private ResultActions login(String name,String password) throws Exception {
        return mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(Map.of("email",name+"@test.local","password",password))));
    }
    @Test void rejectsWeakPasswordsAndCommitsLockoutUntilExactExpiry() throws Exception {
        for(String password:java.util.List.of("lowercase123","UppercaseOnly","Short1")) {
            mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("email","weak@test.local","password",password,"fullName","Weak"))))
                .andExpect(status().isBadRequest());
        }
        long id=register("locked").path("user").path("id").asLong();
        for(int i=1;i<=4;i++)login("locked","wrong").andExpect(status().isUnauthorized());
        assertEquals(4,users.findById(id).orElseThrow().getFailedLoginAttempts());
        login("locked","wrong").andExpect(status().isLocked());
        assertEquals(5,users.findById(id).orElseThrow().getFailedLoginAttempts());
        clock.now=clock.now.plusSeconds(899);
        login("locked","Password123").andExpect(status().isLocked());
        clock.now=clock.now.plusSeconds(1);
        login("locked","Password123").andExpect(status().isOk());
        assertEquals(0,users.findById(id).orElseThrow().getFailedLoginAttempts());
        assertNull(users.findById(id).orElseThrow().getLoginLockedUntil());
        login("locked","wrong").andExpect(status().isUnauthorized());
        login("locked","Password123").andExpect(status().isOk());
        login("locked","wrong").andExpect(status().isUnauthorized());
        assertEquals(1,users.findById(id).orElseThrow().getFailedLoginAttempts());
        jdbc.update("update app_user set enabled=false where id=?",id);
        login("locked","Password123").andExpect(status().isForbidden());
    }
    private static final String INPUT="""
        {"bp":80,"sg":1.020,"al":0,"su":0,"rbc":"normal","bu":36,"sc":1.1,
        "sod":138,"pot":4.2,"hemo":14.6,"wc":7800,"rc":5.1,"htn":"no"}
        """;
    @Test void filtersAndExportsShareUtcBoundsAndNeverExposeOtherPatients() throws Exception {
        String token=register("filter.owner").path("accessToken").asText();
        String other=register("filter.other").path("accessToken").asText();
        mvc.perform(get("/api/predictions/statistics").header("Authorization","Bearer "+token)).andExpect(status().isForbidden());
        when(ai.predict(any())).thenReturn(new AiPrediction("NORMAL"));
        mvc.perform(post("/api/predictions").header("Authorization","Bearer "+token).contentType(MediaType.APPLICATION_JSON).content(INPUT)).andExpect(status().isCreated());
        when(ai.predict(any())).thenReturn(new AiPrediction("CKD_RISK"));
        clock.now=clock.now.plusSeconds(60);
        mvc.perform(post("/api/predictions").header("Authorization","Bearer "+token).contentType(MediaType.APPLICATION_JSON).content(INPUT)).andExpect(status().isCreated());
        mvc.perform(post("/api/predictions").header("Authorization","Bearer "+other).contentType(MediaType.APPLICATION_JSON).content(INPUT)).andExpect(status().isCreated());
        String from="2026-12-17T00:00:00Z",to="2026-12-17T00:01:00Z";
        mvc.perform(get("/api/predictions").header("Authorization","Bearer "+token).param("from",from).param("to",to))
            .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.content[0].outcome").value("NORMAL"));
        mvc.perform(get("/api/predictions/summary").header("Authorization","Bearer "+token).param("from",from).param("to",to))
            .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(1)).andExpect(jsonPath("$.dailyUsage[0].requests").value(1));
        mvc.perform(get("/api/predictions").header("Authorization","Bearer "+token).param("outcome","CKD_RISK"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1));
        String csv=mvc.perform(get("/api/predictions/export").header("Authorization","Bearer "+token).param("from",from).param("to",to))
            .andExpect(status().isOk()).andExpect(header().string("Content-Disposition","attachment; filename=screening-history.csv"))
            .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertEquals(2,csv.lines().count());assertTrue(csv.contains("NORMAL"));assertFalse(csv.contains("CKD_RISK"));assertTrue(csv.contains("disclaimer"));
        long foreign=jdbc.queryForObject("select patient_id from prediction where user_id=(select id from app_user where email='filter.other@test.local')",Long.class);
        for(String path:java.util.List.of("/api/predictions","/api/predictions/export","/api/predictions/summary")) {
            mvc.perform(get(path).header("Authorization","Bearer "+token).param("patientId",Long.toString(foreign))).andExpect(status().isNotFound());
        }
        mvc.perform(get("/api/predictions").header("Authorization","Bearer "+token).param("patientCode","UNKNOWN"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/predictions").header("Authorization","Bearer "+token).param("from",to).param("to",from)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/predictions").header("Authorization","Bearer "+token).param("outcome","bad")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/predictions").header("Authorization","Bearer "+token).param("page","100"))
            .andExpect(status().isBadRequest());
        mvc.perform(get("/api/predictions").header("Authorization","Bearer "+token).param("from","not-a-time")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/predictions").header("Authorization","Bearer "+token).param("status","FAILED"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
        when(ai.predict(any())).thenThrow(new AIProviderException("offline"));
        mvc.perform(post("/api/predictions").header("Authorization","Bearer "+token).contentType(MediaType.APPLICATION_JSON).content(INPUT)).andExpect(status().isServiceUnavailable());
        mvc.perform(get("/api/predictions/summary").header("Authorization","Bearer "+token)).andExpect(status().isOk()).andExpect(jsonPath("$.total").value(2));
    }
    @Test void healthIsAdminOnlyAndReturnsDownWithoutRequiringDatabaseAuthentication() throws Exception {
        when(health.check()).thenReturn(new SystemHealthService.SystemHealth("DOWN",clock.instant(),3,Map.of()));
        mvc.perform(get("/api/admin/health")).andExpect(status().isUnauthorized());
        String patient=register("health.patient").path("accessToken").asText();
        mvc.perform(get("/api/admin/health").header("Authorization","Bearer "+patient)).andExpect(status().isForbidden());
        String admin=json.readTree(mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
            .content("{\"email\":\"admin@renal.local\",\"password\":\"admin-test-12345\"}"))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("accessToken").asText();
        mvc.perform(get("/api/admin/health").header("Authorization","Bearer "+admin)).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("DOWN"));
        mvc.perform(get("/api/admin/stats").header("Authorization","Bearer "+admin).param("from","2026-12-18T00:00:00Z"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.predictions.total").value(0));
    }
}
