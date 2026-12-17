import {apiFetch} from './client.js';
export function filterQuery(filters={}) {return new URLSearchParams(Object.entries(filters).filter(([,value])=>value!=='' && value!=null)).toString();}
export const createPrediction=payload=>apiFetch('/predictions',{method:'POST',body:JSON.stringify(payload)});
export const createBatchPrediction=file=>{const body=new FormData();body.append('file',file);return apiFetch('/predictions/batch',{method:'POST',body});};
export const fetchPredictions=(page=0,size=20,patientId='',filters={})=>apiFetch(`/predictions?${filterQuery({...filters,page,size,...(patientId?{patientId}:{})})}`);
export const fetchPrediction=id=>apiFetch(`/predictions/${encodeURIComponent(id)}`);
export const fetchPredictionSummary=(filters={})=>apiFetch(`/predictions/summary?${filterQuery(filters)}`);
export const exportPredictions=(filters={})=>apiFetch(`/predictions/export?${filterQuery(filters)}`,{responseType:'blob'});
export const fetchStatistics=(filters={})=>apiFetch(`/predictions/statistics?${filterQuery(filters)}`);
