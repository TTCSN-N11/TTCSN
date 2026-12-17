const API_URL = window.RENAL_API_URL || 'http://localhost:8080/api';
export class ApiError extends Error {
  constructor(message,status,errors={}) {super(message);this.status=status;this.errors=errors;}
}
export async function apiFetch(path,options={}) {
  const headers=new Headers(options.headers || {});
  const token=sessionStorage.getItem('accessToken');
  if(token) headers.set('Authorization',`Bearer ${token}`);
  if(options.body && !(options.body instanceof FormData)) headers.set('Content-Type','application/json');
  let response;
  try {response=await fetch(`${API_URL}${path}`,{...options,headers});}
  catch {throw new ApiError('Cannot reach the backend. Check its address and CORS configuration.',0);}
  if(response.ok && options.responseType==='blob') return response.blob();
  const data=response.status===204 ? null : await response.json().catch(()=>null);
  if(response.status===401 && token) {sessionStorage.removeItem('accessToken');window.dispatchEvent(new Event('auth:expired'));}
  if(!response.ok) {
    const errors=data?.errors || {};
    const details=Object.entries(errors).map(([key,value])=>`${key}: ${value}`).join(' · ');
    throw new ApiError(details || data?.detail || `Request failed (${response.status})`,response.status,errors);
  }
  return data;
}
