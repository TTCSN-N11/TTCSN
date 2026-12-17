import test from 'node:test';
import assert from 'node:assert/strict';
import {csvDocument,utcFilters} from '../src/lib/reports.js';

test('CSV quotes delimiters and neutralizes spreadsheet formula cells',()=>{
 const csv=csvDocument([['record','error'],['PAT_1','with "quotes", and newline\nhere'],['=SUM(1,2)',' \t@command']]);
 assert.ok(csv.startsWith('\uFEFF'));assert.ok(csv.includes('"with ""quotes"", and newline\nhere"'));
 assert.ok(csv.includes("\"'=SUM(1,2)\""));assert.ok(csv.includes("\"' \t@command\""));
});
test('filter times preserve exact instants and reject reversed bounds',()=>{
 const values=new Map([['from','2026-12-17T07:00:00+07:00'],['to','2026-12-17T08:00:00+07:00'],['patientCode',' PAT_1 ']]);
 assert.deepEqual(utcFilters(values),{patientCode:'PAT_1',from:'2026-12-17T00:00:00.000Z',to:'2026-12-17T01:00:00.000Z'});
 values.set('to','2026-12-17T06:00:00+07:00');assert.throws(()=>utcFilters(values),/before/);
});
