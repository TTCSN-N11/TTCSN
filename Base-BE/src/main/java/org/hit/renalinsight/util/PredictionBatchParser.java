package org.hit.renalinsight.util;
import org.hit.renalinsight.domain.dto.request.PredictionRequest;
import org.hit.renalinsight.exception.ApiException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.apache.poi.ss.usermodel.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;
@Component
public class PredictionBatchParser {
    private static final int MAX_ROWS=1000;
    private static final int COLUMN_COUNT = 1 + PredictionRequest.FEATURES.size();
    private final ObjectMapper mapper;
    public PredictionBatchParser(ObjectMapper mapper) {this.mapper=mapper;}
    public record BatchInput(int row,PredictionRequest request,String error,String expectedOutcome) {}
    public List<BatchInput> parse(MultipartFile file) {
        if(file==null || file.isEmpty() || file.getSize()>5_000_000) throw bad("Upload a nonempty file up to 5 MB");
        String name=Optional.ofNullable(file.getOriginalFilename()).orElse("").toLowerCase(Locale.ROOT);
        try {
            List<List<String>> rows;
            if(name.endsWith(".csv")) rows=csv(file);
            else if(name.endsWith(".xlsx")) rows=xlsx(file);
            else throw bad("Only CSV and XLSX files are supported");
            if(rows.isEmpty()) throw bad("Missing header");
            List<String> headers=rows.get(0).stream().map(PredictionBatchParser::normalizeHeader).toList();
            int expectedColumns=COLUMN_COUNT+(headers.contains("class")?1:0);
            if (headers.size() != expectedColumns || new HashSet<>(headers).size()!=headers.size()
                || !headers.contains("patientId") || !headers.containsAll(PredictionRequest.FEATURES)) {
                throw bad("Use patientId and all 13 clinical columns once, with an optional Class column for accuracy.");
            }
            List<BatchInput> result=new ArrayList<>();
            for(int i=1;i<rows.size();i++) {
                var row=rows.get(i);if(row.stream().allMatch(String::isBlank)) continue;
                if(result.size()>=MAX_ROWS) throw bad("Maximum 1000 data rows");
                String expectedOutcome=null;
                try {
                    if(row.size()>headers.size()) throw new IllegalArgumentException("Too many values");
                    Map<String,Object> values=new LinkedHashMap<>();
                    for(int j=0;j<headers.size();j++) {String value=j<row.size()?row.get(j).trim():"";if(!value.isBlank()) values.put(headers.get(j),value);}
                    Object label=values.remove("class");
                    expectedOutcome=expectedOutcome(label);
                    if(label!=null && expectedOutcome==null) {
                        result.add(new BatchInput(i+1,null,"Class must be 0 (No CKD) or 1 (CKD), or the corresponding English label",null));
                        continue;
                    }
                    if(!values.containsKey("patientId")) throw new IllegalArgumentException("Missing patientId");
                    result.add(new BatchInput(i+1,mapper.convertValue(values,PredictionRequest.class),null,expectedOutcome));
                } catch(IllegalArgumentException ex) {result.add(new BatchInput(i+1,null,"Invalid field value or missing patientId",expectedOutcome));}
            }
            if(result.isEmpty()) throw bad("The file has no data rows");
            return result;
        } catch(ApiException ex) {throw ex;}
        catch(Exception ex) {throw bad("Invalid CSV or XLSX file");}
    }
    private static String expectedOutcome(Object label) {
        if(label==null) return null;
        return switch(label.toString().strip().toLowerCase(Locale.ROOT)) {
            case "0","0.0","no ckd" -> "NORMAL";
            case "1","1.0","ckd" -> "CKD_RISK";
            default -> null;
        };
    }
    private static String normalizeHeader(String header) {
        String name = header.replace("\uFEFF", "").strip().toLowerCase(Locale.ROOT);
        return switch (name) {
            case "patientid" -> "patientId";
            case "wbcc" -> "wc";
            case "rbcc" -> "rc";
            default -> name;
        };
    }
    private List<List<String>> csv(MultipartFile file) throws IOException {
        try(PushbackReader reader=new PushbackReader(new InputStreamReader(file.getInputStream(),StandardCharsets.UTF_8),1)) {
            List<List<String>> rows=new ArrayList<>();List<String> row=new ArrayList<>();StringBuilder cell=new StringBuilder();
            boolean quoted=false,closed=false;int value;
            while((value=reader.read())!=-1) {
                char c=(char)value;
                if(quoted) {
                    if(c=='"') {int next=reader.read();if(next=='"') cell.append('"');else {quoted=false;closed=true;if(next!=-1) reader.unread(next);}}
                    else cell.append(c);
                } else if(c=='"') {
                    if(cell.length()!=0 || closed) throw bad("Invalid CSV quotes");quoted=true;
                } else if(c==',') {row.add(cell.toString());cell.setLength(0);closed=false;}
                else if(c=='\n' || c=='\r') {
                    if(c=='\r') {int next=reader.read();if(next!=-1 && next!='\n') reader.unread(next);}
                    row.add(cell.toString());cell.setLength(0);rows.add(row);row=new ArrayList<>();closed=false;
                    if(rows.size()>MAX_ROWS+1) throw bad("Maximum 1000 data rows");
                } else {
                    if(closed && !Character.isWhitespace(c)) throw bad("Invalid CSV after closing quote");
                    if(!closed) cell.append(c);
                }
            }
            if(quoted) throw bad("Unclosed CSV quotes");
            if(!row.isEmpty() || cell.length()>0) {row.add(cell.toString());rows.add(row);}
            return rows;
        }
    }
    private List<List<String>> xlsx(MultipartFile file) throws IOException {
        try(Workbook workbook=WorkbookFactory.create(file.getInputStream())) {
            if(workbook.getNumberOfSheets()==0) throw bad("Missing worksheet");
            Sheet sheet=workbook.getSheetAt(0);
            if(sheet.getLastRowNum()>MAX_ROWS) throw bad("Maximum 1000 data rows");
            DataFormatter format=new DataFormatter(Locale.ROOT);List<List<String>> rows=new ArrayList<>();
            for(int i=0;i<=sheet.getLastRowNum();i++) {
                Row source=sheet.getRow(i);List<String> row=new ArrayList<>();
                if(source!=null) {if(source.getLastCellNum()>COLUMN_COUNT+1) throw bad("Too many columns");for(int j=0;j<source.getLastCellNum();j++) row.add(format.formatCellValue(source.getCell(j)));}
                rows.add(row);
            }
            return rows;
        }
    }
    private ApiException bad(String message) {return new ApiException(HttpStatus.BAD_REQUEST,message);}
}
