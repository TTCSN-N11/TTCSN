package org.hit.renalinsight;

import com.fasterxml.jackson.databind.*;
import org.hit.renalinsight.service.ai.*;
import org.hit.renalinsight.domain.entity.Role;
import org.hit.renalinsight.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.io.ByteArrayOutputStream;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class ClinicalAccessIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired UserRepository users;
    @MockBean AIProvider ai;
    @Autowired JdbcTemplate jdbc;

    private static final String CLINICAL_INPUT = """
        {"bp":90,"sg":1.020,"al":0,"su":0,"rbc":"Normal","bu":36,"sc":2.123456,
         "sod":138,"pot":4.2,"hemo":14.6,"wbcc":8000,"rbcc":4.1,"htn":true}
        """;
    private static final String[] BATCH_HEADERS = {
        "patientId","Bp","Sg","Al","Su","Rbc","Bu","Sc","Sod","Pot","Hemo","Wbcc","Rbcc","Htn"
    };
    private static final String[] BATCH_MEASUREMENTS = {
        "90","1.020","0","0","normal","36","1.1","138","4.2","14.6","8000","5.1","no"
    };


    private JsonNode register(String name,String type) throws Exception {
        return body(mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(Map.of("email",name+"@example.test","password","Patient12345","fullName",name,"userType",type,"role","ADMIN"))))
            .andExpect(status().isCreated()));
    }
    private JsonNode body(ResultActions action) throws Exception {return json.readTree(action.andReturn().getResponse().getContentAsString());}
    private String admin() throws Exception {return login("admin@renal.local","admin-test-12345");}
    private String login(String email,String password) throws Exception {
        return body(mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(Map.of("email",email,"password",password)))).andExpect(status().isOk())).path("accessToken").asText();
    }
    private JsonNode doctor(String name) throws Exception {
        JsonNode data=register(name,"DOCTOR");
        mvc.perform(patch("/api/admin/accounts/"+data.path("user").path("id").asLong()+"/review")
            .header("Authorization","Bearer "+admin()).contentType(MediaType.APPLICATION_JSON).content("{\"approved\":true}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.userType").value("DOCTOR"));
        return data;
    }
    @Test void doctorMustWaitForApprovalAndDisabledTokensStopWorking() throws Exception {
        JsonNode request=register("pending.access","DOCTOR");long id=request.path("user").path("id").asLong();
        assertTrue(request.path("accessToken").isNull());
        assertEquals("USER",request.path("user").path("role").asText());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
            .content("{\"email\":\"pending.access@example.test\",\"password\":\"Patient12345\"}"))
            .andExpect(status().isForbidden());
        String admin=admin();
        mvc.perform(patch("/api/admin/accounts/"+id+"/enabled").header("Authorization","Bearer "+admin)
            .contentType(MediaType.APPLICATION_JSON).content("{\"enabled\":true}"))
            .andExpect(status().isConflict());
        mvc.perform(patch("/api/admin/accounts/"+id+"/review").header("Authorization","Bearer "+admin)
            .contentType(MediaType.APPLICATION_JSON).content("{\"approved\":true}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.enabled").value(true));
        String doctor=login("pending.access@example.test","Patient12345");
        mvc.perform(get("/api/predictions/statistics").header("Authorization","Bearer "+doctor))
            .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(0));
        mvc.perform(get("/api/admin/stats").header("Authorization","Bearer "+doctor)).andExpect(status().isForbidden());
        mvc.perform(patch("/api/admin/accounts/"+id+"/enabled").header("Authorization","Bearer "+admin)
            .contentType(MediaType.APPLICATION_JSON).content("{\"enabled\":false}"))
            .andExpect(status().isOk());
        mvc.perform(get("/api/auth/me").header("Authorization","Bearer "+doctor)).andExpect(status().isUnauthorized());
        assertEquals(1,users.findByRole(Role.ADMIN).size());
        mvc.perform(get("/api/admin/stats").header("Authorization","Bearer "+admin))
            .andExpect(status().isOk()).andExpect(jsonPath("$.dailyUsage.length()").value(7));
    }
    @Test void linkedPatientCanReadDoctorResultButCannotWriteItOrReadAnotherPatient() throws Exception {
        long patientId=register("linked.patient","PATIENT").path("user").path("id").asLong();
        String patient=login("linked.patient@example.test","Patient12345");
        register("other.patient","PATIENT");String other=login("other.patient@example.test","Patient12345");
        doctor("linked.doctor");String doctor=login("linked.doctor@example.test","Patient12345");
        when(ai.predict(any())).thenReturn(new AiPrediction("CKD_RISK"));
        JsonNode record=body(mvc.perform(post("/api/patients").header("Authorization","Bearer "+doctor).contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(Map.of("patientCode","PAT_LINKED","patientAccountId",patientId)))).andExpect(status().isCreated()));
        long recordId=record.path("id").asLong();
        String input=CLINICAL_INPUT.replaceFirst("\\{","{\"patientId\":"+recordId+",");
        JsonNode result=body(mvc.perform(post("/api/predictions").header("Authorization","Bearer "+doctor).contentType(MediaType.APPLICATION_JSON).content(input))
            .andExpect(status().isCreated()).andExpect(jsonPath("$.measurements.htn").value("yes"))
            .andExpect(jsonPath("$.measurements.sc").value(2.123456)).andExpect(jsonPath("$.measurements.wc").value(8000)).andExpect(jsonPath("$.disclaimer").isNotEmpty()));
        assertEquals("CKD_RISK", result.path("outcome").asText());
        assertEquals(13, result.path("measurements").size());
        assertFalse(result.has("riskScore"));assertFalse(result.has("modelVersion"));
        assertFalse(result.has("shap"));assertFalse(result.has("egfr"));assertFalse(result.has("stage"));
        jdbc.update("update prediction set measurements_json = ? where id = ?",
            input.replaceFirst("\\{","{\"age\":48,\"dm\":\"no\","), result.path("id").asLong());
        mvc.perform(get("/api/predictions/"+result.path("id").asLong()).header("Authorization","Bearer "+patient)).andExpect(status().isOk())
            .andExpect(jsonPath("$.measurements.age").doesNotExist())
            .andExpect(jsonPath("$.measurements.hemo").value(14.6));
        mvc.perform(get("/api/predictions/"+result.path("id").asLong()).header("Authorization","Bearer "+other)).andExpect(status().isNotFound());
        mvc.perform(post("/api/predictions").header("Authorization","Bearer "+patient).contentType(MediaType.APPLICATION_JSON).content(input)).andExpect(status().isForbidden());
        mvc.perform(get("/api/predictions").param("patientId",Long.toString(recordId)).header("Authorization","Bearer "+other)).andExpect(status().isNotFound());
        mvc.perform(post("/api/predictions").header("Authorization","Bearer "+patient).contentType(MediaType.APPLICATION_JSON)
            .content(CLINICAL_INPUT))
            .andExpect(status().isCreated()).andExpect(jsonPath("$.patientCode").value("SELF_"+patientId));
        mvc.perform(post("/api/patients").header("Authorization","Bearer "+patient).contentType(MediaType.APPLICATION_JSON).content("{\"patientCode\":\"FAKE\"}"))
            .andExpect(status().isForbidden());
    }
    @Test void batchCsvAndXlsxReturnPerRowResultsAndAreDoctorOnly() throws Exception {
        doctor("batch.doctor");String doctor=login("batch.doctor@example.test","Patient12345");
        long id=body(mvc.perform(post("/api/patients").header("Authorization","Bearer "+doctor).contentType(MediaType.APPLICATION_JSON)
            .content("{\"patientCode\":\"BATCH_PAT\"}")).andExpect(status().isCreated())).path("id").asLong();
        when(ai.predict(any())).thenReturn(new AiPrediction("NORMAL"));
        String values = String.join(",", BATCH_MEASUREMENTS);
        String csv = String.join(",", BATCH_HEADERS) + "\r\n\"" + id + "\"," + values
            + "\r\n999999," + values + "\r\n" + id + "," + values.replace("14.6", "") + "\r\n";
        var file=new MockMultipartFile("file","patients.csv","text/csv",csv.getBytes(StandardCharsets.UTF_8));
        mvc.perform(multipart("/api/predictions/batch").file(file).header("Authorization","Bearer "+doctor))
            .andExpect(status().isOk()).andExpect(jsonPath("$[0].prediction.status").value("COMPLETED"))
            .andExpect(jsonPath("$[1].error").value("Patient record not found"))
            .andExpect(jsonPath("$[2].error").value("hemo: must not be null"));
        try(var workbook=new XSSFWorkbook();var output=new ByteArrayOutputStream()) {
            var sheet=workbook.createSheet();var header=sheet.createRow(0);
            for (int i=0; i<BATCH_HEADERS.length; i++) header.createCell(i).setCellValue(BATCH_HEADERS[i]);
            var row=sheet.createRow(1);
            row.createCell(0).setCellValue(id);
            for (int i=0; i<BATCH_MEASUREMENTS.length; i++) {
                row.createCell(i+1).setCellValue(BATCH_MEASUREMENTS[i]);
            }
            workbook.write(output);
            mvc.perform(multipart("/api/predictions/batch").file(new MockMultipartFile("file","patients.xlsx","application/octet-stream",output.toByteArray())).header("Authorization","Bearer "+doctor))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].prediction.status").value("COMPLETED"));
        }
        when(ai.predict(any())).thenReturn(new AiPrediction("NORMAL"))
            .thenThrow(new AIProviderException("offline")).thenReturn(new AiPrediction("CKD_RISK"));
        var mixed=new MockMultipartFile("file","mixed.csv","text/csv",
            (String.join(",",BATCH_HEADERS)+"\n"+(id+","+values+"\n").repeat(3)).getBytes(StandardCharsets.UTF_8));
        mvc.perform(multipart("/api/predictions/batch").file(mixed).header("Authorization","Bearer "+doctor))
            .andExpect(status().isOk()).andExpect(jsonPath("$[0].prediction.status").value("COMPLETED"))
            .andExpect(jsonPath("$[1].error").isNotEmpty()).andExpect(jsonPath("$[1].prediction").isEmpty())
            .andExpect(jsonPath("$[2].prediction.status").value("COMPLETED"));
        mvc.perform(get("/api/predictions/summary").param("patientId",Long.toString(id)).header("Authorization","Bearer "+doctor))
            .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(4));
        register("batch.patient","PATIENT");String patient=login("batch.patient@example.test","Patient12345");
        mvc.perform(multipart("/api/predictions/batch").file(file).header("Authorization","Bearer "+patient)).andExpect(status().isForbidden());
        var duplicate=new MockMultipartFile("file","duplicate.csv","text/csv",("patientId,wc,wbcc\n"+id+",8000,9000\n").getBytes(StandardCharsets.UTF_8));
        mvc.perform(multipart("/api/predictions/batch").file(duplicate).header("Authorization","Bearer "+doctor)).andExpect(status().isBadRequest());
    }
    @Test void invalidMeasurementsAreRejectedBeforeCallingAiAndFailuresAreNotSaved() throws Exception {
        register("validation.patient","PATIENT");String patient=login("validation.patient@example.test","Patient12345");
        mvc.perform(post("/api/predictions").header("Authorization","Bearer "+patient).contentType(MediaType.APPLICATION_JSON)
            .content(CLINICAL_INPUT.replace("14.6","null"))).andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.hemo").value("must not be null"));
        mvc.perform(post("/api/predictions").header("Authorization","Bearer "+patient).contentType(MediaType.APPLICATION_JSON)
            .content(CLINICAL_INPUT.replace("1.020","1.012"))).andExpect(status().isBadRequest());
        mvc.perform(post("/api/predictions").header("Authorization","Bearer "+patient).contentType(MediaType.APPLICATION_JSON)
            .content(CLINICAL_INPUT.replace("\"al\":0","\"al\":6"))).andExpect(status().isBadRequest());
        verifyNoInteractions(ai);
        when(ai.predict(any())).thenThrow(new AIProviderException("AI unavailable"));
        mvc.perform(post("/api/predictions").header("Authorization","Bearer "+patient).contentType(MediaType.APPLICATION_JSON)
            .content(CLINICAL_INPUT))
            .andExpect(status().isServiceUnavailable());
        mvc.perform(get("/api/predictions/summary").header("Authorization","Bearer "+patient))
            .andExpect(status().isOk()).andExpect(jsonPath("$.failed").value(0)).andExpect(jsonPath("$.total").value(0));
    }
}
