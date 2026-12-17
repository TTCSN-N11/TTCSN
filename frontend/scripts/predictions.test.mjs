import test from 'node:test';
import assert from 'node:assert/strict';
import {outcomeLabel,predictionAccuracy,rowAccuracy,summarizeBatchAccuracy} from '../src/lib/predictions.js';

const result=(expected,actual)=>({expectedOutcome:expected,prediction:{status:'COMPLETED',outcome:actual}});
test('single prediction accuracy requires a known reference and a valid result',()=>{
 assert.equal(predictionAccuracy({status:'COMPLETED',outcome:'CKD_RISK'},'CKD_RISK'),100);
 assert.equal(predictionAccuracy({status:'COMPLETED',outcome:'CKD_RISK'},'NORMAL'),0);
 assert.equal(predictionAccuracy({status:'COMPLETED',outcome:'CKD_RISK'},null),null);
 assert.equal(predictionAccuracy({status:'FAILED',outcome:null},'CKD_RISK'),null);
 assert.equal(predictionAccuracy({status:'COMPLETED',outcome:null},'NORMAL'),null);
});
test('binary classes have explicit English labels',()=>{
 assert.equal(outcomeLabel('CKD_RISK'),'CKD');assert.equal(outcomeLabel('NORMAL'),'No CKD');
 assert.equal(outcomeLabel(null),'N/A');
});
test('accuracy measures agreement and excludes missing labels and failed rows',()=>{
 const correct=result('NORMAL','NORMAL');const wrong=result('NORMAL','CKD_RISK');
 const unlabeled=result(null,'NORMAL');const failed={expectedOutcome:'NORMAL',error:'AI unavailable'};
 assert.equal(rowAccuracy(correct),100);assert.equal(rowAccuracy(wrong),0);
 assert.equal(rowAccuracy(unlabeled),null);assert.equal(rowAccuracy(failed),null);
 assert.deepEqual(summarizeBatchAccuracy([correct,wrong,unlabeled,failed]),{evaluated:2,correct:1,percent:50});
 assert.deepEqual(summarizeBatchAccuracy([unlabeled,failed]),{evaluated:0,correct:0,percent:null});
});
