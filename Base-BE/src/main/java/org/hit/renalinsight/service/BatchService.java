package org.hit.renalinsight.service;
import org.hit.renalinsight.util.PredictionBatchParser;
import org.hit.renalinsight.domain.dto.response.BatchRowResponse;
import org.hit.renalinsight.domain.dto.response.PredictionResponse;
import org.hit.renalinsight.exception.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import java.util.*;
@Service
public class BatchService {
    private final AuthService auth;private final PredictionService predictions;private final PredictionBatchParser parser;
    public BatchService(AuthService auth,PredictionService predictions,PredictionBatchParser parser) {this.auth=auth;this.predictions=predictions;this.parser=parser;}
    public List<BatchRowResponse> process(Long userId,MultipartFile file) {
        auth.requireDoctor(userId);var inputs=parser.parse(file);List<BatchRowResponse> results=new ArrayList<>();
        for(var input:inputs) {
            if(input.error()!=null) {results.add(response(input,null,input.error()));continue;}
            try {results.add(response(input,predictions.predict(userId,input.request()),null));}
            catch(ApiException ex) {results.add(response(input,null,ex.getMessage()));}
        }
        return results;
    }
    private BatchRowResponse response(PredictionBatchParser.BatchInput input,PredictionResponse prediction,String error) {
        Double accuracy=null;
        if(error==null && input.expectedOutcome()!=null && prediction!=null && "COMPLETED".equals(prediction.status())) {
            accuracy=input.expectedOutcome().equals(prediction.outcome())?100.0:0.0;
        }
        return new BatchRowResponse(input.row(),prediction,error,input.expectedOutcome(),accuracy);
    }
}
