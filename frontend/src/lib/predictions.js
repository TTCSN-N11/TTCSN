export function outcomeLabel(outcome) {
 return outcome==='CKD_RISK'?'CKD':outcome==='NORMAL'?'No CKD':'N/A';
}
export function predictionAccuracy(prediction,expectedOutcome) {
 if(prediction?.status!=='COMPLETED' || !['CKD_RISK','NORMAL'].includes(expectedOutcome))return null;
 if(!['CKD_RISK','NORMAL'].includes(prediction.outcome))return null;
 return expectedOutcome===prediction.outcome?100:0;
}
export function rowAccuracy(row) {
 return row.error?null:predictionAccuracy(row.prediction,row.expectedOutcome);
}
export function summarizeBatchAccuracy(rows) {
 const evaluated=rows.map(rowAccuracy).filter(value=>value!==null);
 const correct=evaluated.filter(value=>value===100).length;
 return {evaluated:evaluated.length,correct,percent:evaluated.length?100*correct/evaluated.length:null};
}
