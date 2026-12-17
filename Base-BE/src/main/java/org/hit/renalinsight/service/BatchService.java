package org.hit.renalinsight.service;
import org.hit.renalinsight.util.PredictionBatchParser;
import org.hit.renalinsight.domain.dto.response.BatchRowResponse;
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
            if(input.error()!=null) {results.add(new BatchRowResponse(input.row(),null,input.error()));continue;}
            try {results.add(new BatchRowResponse(input.row(),predictions.predict(userId,input.request()),null));}
            catch(ApiException ex) {results.add(new BatchRowResponse(input.row(),null,ex.getMessage()));}
        }
        return results;
    }
}
