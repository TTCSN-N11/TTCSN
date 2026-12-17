package org.hit.renalinsight.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Map;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.hit.renalinsight.domain.dto.request.PredictionRequest;
import org.hit.renalinsight.domain.dto.response.PredictionResponse;
import org.hit.renalinsight.exception.ApiException;
import org.hit.renalinsight.util.PredictionBatchParser;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class BatchAccuracyTest {
    private static final String HEADER="patientId,bp,sg,al,su,rbc,bu,sc,sod,pot,hemo,wc,rc,htn";
    private static final String VALUES="1,80,1.020,0,0,normal,36,1.1,138,4.2,14.6,7800,5.1,no";
    private final AuthService auth=mock(AuthService.class);
    private final PredictionService predictions=mock(PredictionService.class);
    private final PredictionBatchParser parser=new PredictionBatchParser(new ObjectMapper());
    private final BatchService service=new BatchService(auth,predictions,parser);
    private MockMultipartFile csv(String content) {return new MockMultipartFile("file","test.csv","text/csv",content.getBytes(StandardCharsets.UTF_8));}
    private PredictionResponse predicted(String outcome) {
        return new PredictionResponse(1L,1L,"TEST","COMPLETED",outcome,null,Instant.EPOCH,Map.of(),"Screening only");
    }
    @Test void computesAgreementWithoutSendingTheReferenceLabelToPrediction() {
        when(predictions.predict(eq(2L),any())).thenReturn(predicted("NORMAL"),predicted("CKD_RISK"),predicted("CKD_RISK"));
        var results=service.process(2L,csv(HEADER+",Class\n"+VALUES+",No CKD\n"+VALUES+",1\n"+VALUES+",0\n"));
        assertEquals(100.0,results.get(0).accuracy());assertEquals("NORMAL",results.get(0).expectedOutcome());
        assertEquals(100.0,results.get(1).accuracy());assertEquals(0.0,results.get(2).accuracy());
        var requests=ArgumentCaptor.forClass(PredictionRequest.class);
        verify(predictions,times(3)).predict(eq(2L),requests.capture());
        for(var request:requests.getAllValues()) {
            assertEquals(13,request.clinicalFeatures().size());
            assertFalse(request.clinicalFeatures().containsKey("class"));assertFalse(request.clinicalFeatures().containsKey("Class"));
            assertEquals("normal",request.rbc());assertEquals("no",request.htn());
        }
    }
    @Test void missingOrBlankReferenceLabelsHaveNoAccuracy() {
        when(predictions.predict(eq(2L),any())).thenReturn(predicted("NORMAL"));
        assertNull(service.process(2L,csv(HEADER+"\n"+VALUES+"\n")).get(0).accuracy());
        var blank=service.process(2L,csv(HEADER+",Class\n"+VALUES+",\n")).get(0);
        assertNull(blank.accuracy());assertNull(blank.expectedOutcome());
    }
    @Test void anInvalidLabelOnlyRejectsItsOwnRow() {
        when(predictions.predict(eq(2L),any())).thenReturn(predicted("NORMAL"),predicted("CKD_RISK"));
        var results=service.process(2L,csv(HEADER+",Class\n"+VALUES+",0\n"+VALUES+",2\n"+VALUES+",CKD\n"));
        assertEquals(100.0,results.get(0).accuracy());
        assertNull(results.get(1).prediction());assertNull(results.get(1).accuracy());assertTrue(results.get(1).error().contains("Class must"));
        assertEquals(100.0,results.get(2).accuracy());verify(predictions,times(2)).predict(eq(2L),any());
    }
    @Test void failedPredictionsAreUnscoredRatherThanIncorrect() {
        when(predictions.predict(eq(2L),any())).thenThrow(new ApiException(HttpStatus.SERVICE_UNAVAILABLE,"AI unavailable"));
        var row=service.process(2L,csv(HEADER+",Class\n"+VALUES+",0\n")).get(0);
        assertEquals("AI unavailable",row.error());assertEquals("NORMAL",row.expectedOutcome());assertNull(row.accuracy());
    }
    @Test void xlsxAcceptsAnOptionalNumericClassColumn() throws Exception {
        try(var workbook=new XSSFWorkbook();var output=new ByteArrayOutputStream()) {
            var sheet=workbook.createSheet("Batch");var header=sheet.createRow(0);var values=sheet.createRow(1);
            var names=(HEADER+",Class").split(",");var clinical=VALUES.split(",");
            for(int i=0;i<names.length;i++)header.createCell(i).setCellValue(names[i]);
            for(int i=0;i<clinical.length;i++)values.createCell(i).setCellValue(clinical[i]);
            values.createCell(14).setCellValue(1);workbook.write(output);
            var file=new MockMultipartFile("file","test.xlsx","application/octet-stream",output.toByteArray());
            var row=parser.parse(file).get(0);assertEquals("CKD_RISK",row.expectedOutcome());assertNull(row.error());
        }
    }
    @Test void duplicateLabelsAndUnexpectedColumnsRemainInvalid() {
        assertThrows(ApiException.class,()->parser.parse(csv(HEADER+",Class,class\n"+VALUES+",0,0\n")));
        assertThrows(ApiException.class,()->parser.parse(csv(HEADER+",unexpected\n"+VALUES+",0\n")));
    }
}
