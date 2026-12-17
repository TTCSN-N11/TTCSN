export function csvCell(value) {
 let text=String(value??'');
 if(/^[\s]*[=+@-]/.test(text))text=`'${text}`;
 return `"${text.replaceAll('"','""')}"`;
}
export function csvDocument(rows) {return '\uFEFF'+rows.map(row=>row.map(csvCell).join(',')).join('\r\n')+'\r\n';}
export function utcFilters(values) {
 const result={};
 for(const key of ['patientCode','outcome','status'])if(values.get(key)?.trim())result[key]=values.get(key).trim();
 for(const key of ['from','to'])if(values.get(key))result[key]=new Date(values.get(key)).toISOString();
 if(result.from && result.to && result.from>=result.to)throw new Error('Start time must be before end time.');
 return result;
}
export function downloadFile(blob,name) {
 const url=URL.createObjectURL(blob);const link=document.createElement('a');link.href=url;link.download=name;link.click();
 setTimeout(()=>URL.revokeObjectURL(url),1000);
}
