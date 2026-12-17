import {apiFetch} from './client.js';
import {filterQuery} from './predictions.js';
export const fetchAccounts=(page=0)=>apiFetch(`/admin/accounts?page=${page}&size=20`);
export const fetchAdminStats=(filters={})=>apiFetch(`/admin/stats?${filterQuery(filters)}`);
export const fetchAdminHealth=()=>apiFetch('/admin/health');
export const reviewDoctor=(id,approved)=>apiFetch(`/admin/accounts/${id}/review`,{method:'PATCH',body:JSON.stringify({approved})});
export const setAccountEnabled=(id,enabled)=>apiFetch(`/admin/accounts/${id}/enabled`,{method:'PATCH',body:JSON.stringify({enabled})});
export const setAccountType=(id,userType)=>apiFetch(`/admin/accounts/${id}/type`,{method:'PATCH',body:JSON.stringify({userType})});
