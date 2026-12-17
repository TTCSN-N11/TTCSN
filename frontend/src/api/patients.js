import {apiFetch} from './client.js';
export const fetchPatients=(page=0,size=20)=>apiFetch(`/patients?page=${page}&size=${size}`);
export const createPatient=payload=>apiFetch('/patients',{method:'POST',body:JSON.stringify(payload)});
