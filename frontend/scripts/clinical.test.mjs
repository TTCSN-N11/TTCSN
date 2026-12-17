import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {fields,measurementsFromForm,canScreen} from '../src/lib/clinical.js';

const measurements={bp:80,sg:1.02,al:0,su:0,rbc:'normal',bu:36,sc:1.1,sod:138,pot:4.2,hemo:14.6,wc:7800,rc:5.1,htn:'no'};
function formWithMeasurements() {
 const form=new FormData();
 for(const [key,value] of Object.entries(measurements))form.set(key,String(value));
 form.set('sg','1.020');
 return form;
}

test('The form and CSV template use the same 13 model inputs',()=>{
 const keys=Object.keys(measurements);
 assert.deepEqual(fields.map(field=>field.key),keys);
 const csv=readFileSync(new URL('../src/sample-patients.csv',import.meta.url),'utf8');
 assert.equal(csv.trim(),['patientId',...keys].join(','));
});
test('All values are sent with their clinical types, including zeros',()=>{
 assert.deepEqual(measurementsFromForm(formWithMeasurements()),measurements);
});
test('A reference label is never included among the AI inputs',()=>{
 const form=formWithMeasurements();form.set('referenceOutcome','CKD_RISK');
 assert.deepEqual(measurementsFromForm(form),measurements);
 assert.equal(Object.keys(measurementsFromForm(form)).length,13);
});
test('Missing and invalid measurements are rejected by field',()=>{
 const form=formWithMeasurements();
 form.delete('hemo');
 assert.throws(()=>measurementsFromForm(form),/Enter a value for Hemoglobin/);
 form.set('hemo','14.6');
 form.set('sg','1.012');
 assert.throws(()=>measurementsFromForm(form),/Invalid value for Specific gravity/);
});
test('Non-finite and out-of-range measurements are rejected',()=>{
 const form=formWithMeasurements();
 form.set('bp','NaN');assert.throws(()=>measurementsFromForm(form),/Invalid value/);
 form.set('bp','250');assert.throws(()=>measurementsFromForm(form),/Invalid value/);
});
test('Patient records created by a doctor remain read-only for patients',()=>{
 assert.equal(canScreen({role:'USER',userType:'PATIENT'},{selfAssessment:false}),false);
 assert.equal(canScreen({role:'USER',userType:'PATIENT'},{selfAssessment:true}),true);
 assert.equal(canScreen({role:'USER',userType:'DOCTOR'},{selfAssessment:false}),true);
 assert.equal(canScreen({role:'ADMIN'},{selfAssessment:true}),false);
});
