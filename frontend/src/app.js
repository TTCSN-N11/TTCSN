import {login,register,fetchCurrentUser} from './api/auth.js';
import {createPrediction,createBatchPrediction,fetchPredictions,fetchPrediction,fetchPredictionSummary,exportPredictions,fetchStatistics} from './api/predictions.js';
import {fetchPatients,createPatient} from './api/patients.js';
import {fetchAccounts,fetchAdminStats,reviewDoctor,setAccountEnabled,setAccountType,fetchAdminHealth} from './api/admin.js';
import {groups,fields,references,disclaimer,measurementsFromForm,canScreen} from './lib/clinical.js';

import {csvDocument,utcFilters,downloadFile} from './lib/reports.js';
import {outcomeLabel,predictionAccuracy,rowAccuracy,summarizeBatchAccuracy} from './lib/predictions.js';

const $=selector=>document.querySelector(selector);
const state={user:null,registerMode:false,view:'overview',renderId:0,patientPage:0,selectorPage:0,historyPage:0,accountPage:0,selected:null,historyPatient:'',predictionId:null,batch:null,pending:false,filters:{},statsFilters:null,historySize:20,singleReferences:{}};
const escapeHtml=value=>String(value??'').replace(/[&<>'"]/g,char=>({'&':'&amp;','<':'&lt;','>':'&gt;',"'":'&#39;','"':'&quot;'}[char]));
const date=value=>value?new Intl.DateTimeFormat('en',{dateStyle:'medium',timeStyle:'short'}).format(new Date(value)):'—';
const isAdmin=()=>state.user?.role==='ADMIN';
const isDoctor=()=>state.user?.userType==='DOCTOR' && !isAdmin();
const roleName=()=>isAdmin()?'Administrator':isDoctor()?'Doctor':'Patient';
const recordName=p=>p.selfAssessment?'Personal assessment':p.patientCode;
const notice=(text)=>`<div class="disclaimer"><span>i</span><p>${escapeHtml(text)}</p></div>`;
const empty=text=>`<div class="empty">${escapeHtml(text)}</div>`;
const badge=(text,type='completed')=>`<span class="status ${type}">${escapeHtml(text)}</span>`;
function toast(message,error=false) {const el=$('#toast');el.textContent=message;el.className=`toast show${error?' error':''}`;clearTimeout(toast.timer);toast.timer=setTimeout(()=>{el.className='toast';},6000);}
function busy(button,working,text='Working…') {if(working)button.dataset.label=button.textContent;button.disabled=working;button.textContent=working?text:button.dataset.label;}
function intro(title,subtitle,actions='') {return `<div class="page-intro"><div><p class="eyebrow">${roleName()} workspace</p><h1>${escapeHtml(title)}</h1><p>${escapeHtml(subtitle)}</p></div>${actions}</div>`;}
function pager(data,kind) {return data.totalPages>1?`<div class="pagination"><button data-action="page" data-kind="${kind}" data-page="${data.page-1}" ${data.page===0?'disabled':''}>← Previous</button><span>Page ${data.page+1} of ${data.totalPages}</span><button data-action="page" data-kind="${kind}" data-page="${data.page+1}" ${data.page+1>=data.totalPages?'disabled':''}>Next →</button></div>`:'';}
function setAuthMode(value) {
 state.registerMode=value;
 $('#nameField').classList.toggle('hidden',!value);$('#typeField').classList.toggle('hidden',!value);
 $('#nameField input').required=value;$('#passwordHint').classList.toggle('hidden',!value);
 $('#authTitle').textContent=value?'Create an account':'Sign in';
 $('#authSubtitle').textContent=value?'Choose a patient account or apply as a doctor.':'Continue to your kidney health workspace.';
 $('#authAction').textContent=value?'Create account':'Sign in';
 $('#authToggle').textContent=value?'Already registered? Sign in':'Need an account? Create one';
 $('#authForm [name=password]').autocomplete=value?'new-password':'current-password';
 const password=$('#authForm [name=password]');if(value){password.setAttribute('pattern','(?=.*[A-Z])(?=.*[0-9]).{8,}');password.title='At least 8 characters, including an uppercase letter and a digit';}else{password.removeAttribute('pattern');password.removeAttribute('title');}$('#authError').textContent='';
}
$('#authToggle').addEventListener('click',()=>setAuthMode(!state.registerMode));
$('#authForm [name=userType]').addEventListener('change',event=>{$('#typeNote').textContent=event.target.value==='DOCTOR'?'An administrator must approve your application before you can sign in.':'Patients can sign in immediately.';});
$('#authForm').addEventListener('submit',async event=>{
 event.preventDefault();const form=event.currentTarget;if(!form.reportValidity())return;
 const button=$('#authSubmit');button.disabled=true;$('#authAction').textContent=state.registerMode?'Creating account…':'Signing in…';
 const values=new FormData(form);const payload={email:values.get('email').trim(),password:values.get('password')};
 if(state.registerMode){payload.fullName=values.get('fullName').trim();payload.userType=values.get('userType');}
 try {
  const result=await (state.registerMode?register:login)(payload);
  form.elements.password.value='';
  if(!result.accessToken) {setAuthMode(false);toast('Doctor application submitted. Wait for admin approval before signing in.');return;}
  sessionStorage.setItem('accessToken',result.accessToken);state.user=result.user;await showApp();
 } catch(error){$('#authError').textContent=error.message;}
 finally {button.disabled=false;$('#authAction')?.remove();button.innerHTML=`<span id="authAction">${state.registerMode?'Create account':'Sign in'}</span><span>→</span>`;}
});
function logout() {
 clearTimeout(health.timer);state.filters={};state.statsFilters=null;state.historySize=20;state.singleReferences={};clearTimeout(toast.timer);$('#toast').className='toast';$('#toast').textContent='';
 sessionStorage.removeItem('accessToken');state.user=null;state.selected=null;state.batch=null;state.pending=false;state.renderId++;
 state.patientPage=0;state.historyPage=0;state.accountPage=0;state.selectorPage=0;state.historyPatient='';
 $('#content').innerHTML='';$('#appView').classList.add('hidden');$('#authView').classList.remove('hidden');$('#authForm').elements.password.value='';setAuthMode(false);
}
$('#logout').addEventListener('click',logout);window.addEventListener('auth:expired',()=>{logout();toast('Session expired. Please sign in again.',true);});
$('#menuButton').addEventListener('click',()=>$('.sidebar').classList.toggle('open'));
function navItems(){return isAdmin()?[['overview','⌂','System overview'],['accounts','♙','Accounts'],['statistics','▥','Statistics'],['health','◉','System health']]:[['overview','⌂','Overview'],['patients','♡',isDoctor()?'Patient records':'My records'],['screening','＋',isDoctor()?'New screening':'Self-assessment'],...(isDoctor()?[['batch','⇧','Batch upload']]:[]),['history','≡','History'],...(isDoctor()?[['statistics','▥','Statistics']]:[])];}
async function showApp() {
 state.user=await fetchCurrentUser();
 $('#userName').textContent=state.user.fullName;$('#userEmail').textContent=state.user.email;$('#userRole').textContent=roleName();$('#roleBadge').textContent=roleName();$('#accountId').textContent=`Account ID: ${state.user.id}`;$('#avatar').textContent=state.user.fullName.charAt(0).toUpperCase();
 $('#navigation').innerHTML=navItems().map(([view,icon,label])=>`<button class="nav-item" data-nav="${view}"><span>${icon}</span>${label}</button>`).join('');
 $('#authView').classList.add('hidden');$('#appView').classList.remove('hidden');await navigate('overview');
}
async function navigate(view) {
 if(state.pending){toast('Please wait for the current request to finish.');return;}
 if(!state.user)return;
 if(!navItems().some(([id])=>id===view) && view!=='detail')view='overview';
 clearTimeout(health.timer);state.view=view;const renderId=++state.renderId;
 $('#pageTitle').textContent=view==='detail'?'Screening detail':navItems().find(([id])=>id===view)?.[2]||'Overview';
 document.querySelectorAll('[data-nav]').forEach(button=>button.classList.toggle('active',button.dataset.nav===view));$('.sidebar').classList.remove('open');
 $('#content').innerHTML='<div class="empty" role="status">Loading…</div>';
 try {
  const html=await ({overview,patients,screening,batch,history,accounts,detail,statistics,health}[view])();
  if(renderId!==state.renderId || !state.user)return;
  $('#content').innerHTML=html;if(view==='health')health.timer=setTimeout(()=>{if(state.view==='health' && state.user)navigate('health');},30000);$('#content').focus({preventScroll:true});window.scrollTo({top:0,behavior:'smooth'});
 } catch(error){if(renderId===state.renderId && state.user)$('#content').innerHTML=`<div class="panel">${empty(error.message)}<button class="secondary" data-action="retry">Try again</button></div>`;}
}
function predictionTable(records) {
 if(!records.length)return empty('No screenings have been recorded yet.');
 return `<div class="table-scroll"><table class="data-table"><thead><tr><th>Record</th><th>Submitted</th><th>Status</th><th>Result</th><th>Detail</th></tr></thead><tbody>${records.map(row=>`<tr><td>${escapeHtml(row.patientCode)}</td><td>${date(row.createdAt)}</td><td>${badge(row.status,row.status.toLowerCase())}</td><td>${row.outcome==='CKD_RISK'?'<span class="risk">CKD</span>':row.outcome==='NORMAL'?'<span class="normal">No CKD</span>':'—'}</td><td><button class="table-link" data-action="detail" data-id="${row.id}">View →</button></td></tr>`).join('')}</tbody></table></div>`;
}
function statsCards(values) {return `<div class="stat-grid">${values.map(([label,value,description])=>`<article class="stat"><span class="stat-icon green">◈</span><div><small>${label}</small><strong>${escapeHtml(value)}</strong><p>${description}</p></div></article>`).join('')}</div>`;}
async function overview() {
 if(isAdmin()){
  const data=await fetchAdminStats();const stats=data.predictions;
  const rate=stats.completed?`${(100*stats.ckdRisk/stats.completed).toFixed(1)}%`:'—';
  return intro('System overview','Screening activity and account administration.')+statsCards([['Accounts',data.accounts,'Registered accounts'],['Pending doctors',data.pendingDoctors,'Awaiting your decision'],['Screenings',stats.total,'All recorded requests'],['CKD label proportion',rate,'Of completed screenings, not a diagnosis']])+`<div class="panel"><h3>Usage in the last seven days (UTC)</h3><div class="usage-days">${data.dailyUsage.map(day=>`<div><small>${escapeHtml(day.date)}</small><strong>${day.requests}</strong><span>requests</span></div>`).join('')}</div></div><div class="panel"><h3>Doctor applications</h3><p class="muted">Review new applications before granting clinical access.</p><button class="primary" data-nav="accounts">Manage accounts →</button></div>`;
 }
 const [stats,recent,records]=await Promise.all([fetchPredictionSummary(),fetchPredictions(0,5),fetchPatients(0,1)]);
 return `<div class="hero"><div><p class="eyebrow">${roleName()} workspace</p><h1>Welcome, ${escapeHtml(state.user.fullName)}.</h1><p>${isDoctor()?'Manage patient records and review screening results.':'Keep your measurements and screening history together.'}</p><button class="light-button" data-nav="screening">Start a screening →</button></div><div class="kidney-orbit" aria-hidden="true"><span>RI</span></div></div>`+statsCards([['Patient records',records.totalElements,'Available to your account'],['Screenings',stats.total,'Visible screening requests'],['CKD',stats.ckdRisk,'Completed model results'],['AI failures',stats.failed,'Requests without a valid AI response']])+`<div class="panel"><div class="panel-head"><h3>Latest screenings</h3><button class="text-button" data-nav="history">View all →</button></div>${predictionTable(recent.content)}</div>`;
}
async function patients() {
 const data=await fetchPatients(state.patientPage,20);
 return intro(isDoctor()?'Patient records':'My records',isDoctor()?'Use anonymous reference codes. Link an active patient account by its ID.':'Personal records support self-assessment. Linked doctor records are available for viewing.')+
 (isDoctor()?`<form id="patientForm" class="panel record-form"><h3>Create patient record</h3><div class="fields three"><label>Anonymous reference code<input name="patientCode" required maxlength="80" pattern="[A-Za-z0-9_-]+" placeholder="PAT_001"></label><label>Patient account ID (optional)<input name="patientAccountId" type="number" min="1" step="1" placeholder="Shown in the patient profile"></label><button class="primary" type="submit">Create record</button></div><p class="muted small">Do not enter names, phone numbers or addresses in the reference code.</p></form>`:'')+
 `<div class="panel"><h3>${data.totalElements} records</h3>${data.content.length?`<div class="table-scroll"><table class="data-table"><thead><tr><th>Record</th><th>ID for batch upload</th><th>Patient account</th><th>Created</th><th>Actions</th></tr></thead><tbody>${data.content.map(p=>`<tr><td><strong>${escapeHtml(recordName(p))}</strong>${p.selfAssessment?'':`<br><small>${escapeHtml(p.patientCode)}</small>`}</td><td>${p.id}</td><td>${p.patientAccountId??'Not linked'}</td><td>${date(p.createdAt)}</td><td><div class="row-actions"><button class="table-link" data-action="record-history" data-id="${p.id}">History</button>${canScreen(state.user,p)?`<button class="table-link" data-action="record-screen" data-id="${p.id}" data-code="${escapeHtml(p.patientCode)}" data-self="${p.selfAssessment}">Screen →</button>`:''}</div></td></tr>`).join('')}</tbody></table></div>`:empty('No patient records yet.')}${pager(data,'patients')}</div>`;
}
async function screening() {
 const data=await fetchPatients(state.selectorPage,20);
 const writable=data.content.filter(p=>canScreen(state.user,p));
 let selected=state.selected;
 if(!isDoctor()){
  const self=data.content.find(p=>p.selfAssessment);
  if(self)selected=self;
  else if(!selected?.selfAssessment && data.totalPages>1){state.selectorPage++;return screening();}
 } else if(!selected)selected=writable[0];
 if(!selected)return intro('New screening','Create a patient record to begin.')+`<div class="panel">${empty('No writable record is available.')}<button class="primary" data-nav="patients">Patient records →</button></div>`;
 state.selected=selected;
 const options=[...(writable.some(p=>p.id===selected.id)?[]:[selected]),...writable];
 const groupHtml=groups.map(group=>`<fieldset><legend>${group.title}</legend><div class="fields three">${group.fields.map(field=>{
  const control=field.options
   ? `<select name="${field.key}" required><option value="">Select a value</option>${field.options.map(([value,label])=>`<option value="${value}">${label}</option>`).join('')}</select>`
   : `<input name="${field.key}" type="number" min="${field.min}" max="${field.max}" step="any" required>`;
  return `<label>${field.label}${control}<small>${field.unit||''}${field.options?'':` · Input range ${field.min}–${field.max}`}</small>${references[field.key]?`<small class="lab-reference">${references[field.key].text} <a href="${references[field.key].url}" target="_blank" rel="noopener noreferrer">Source</a></small>`:''}</label>`;
 }).join('')}</div></fieldset>`).join('');
 return intro(isDoctor()?'New CKD risk screening':'Personal kidney risk screening','Enter all 13 measurements from your clinical record.')+
 `<div class="panel record-form"><label for="recordSelect">Patient record</label><select id="recordSelect">${options.map(p=>`<option value="${p.id}" ${p.id===selected.id?'selected':''}>${escapeHtml(recordName(p))} · ID ${p.id}</option>`).join('')}</select>${isDoctor()?pager(data,'selector'):''}</div>`+
 notice('General reference values are shown for comparison, not as personalized targets. Adult sex-specific examples do not apply to all ages or circumstances. Use the reference interval on your own laboratory report; being within a range does not rule out kidney disease. Input limits are separate from clinical reference values.')+
 `<form id="predictionForm" class="clinical-form">${groupHtml}<fieldset><legend>Accuracy check (optional)</legend><label>Reference label (optional)<select name="referenceOutcome"><option value="">Not supplied</option><option value="CKD_RISK">CKD</option><option value="NORMAL">No CKD</option></select><small>Use the known Class label of a test case to check correctness. This label is not sent to the AI model.</small></label></fieldset>${notice(disclaimer)}<div class="form-actions"><button type="reset" class="secondary">Clear form</button><button type="submit" class="primary">Run risk screening →</button></div></form><div id="resultSlot"></div>`;
}
function resultCard(result) {
 const completed=result.status==='COMPLETED';
 const expectedOutcome=state.singleReferences[result.id]||null;
 const accuracy=predictionAccuracy(result,expectedOutcome);
 const accuracyNote=expectedOutcome?`Compared with reference label: ${outcomeLabel(expectedOutcome)}. This is not prediction confidence.`:'No reference label supplied. Accuracy cannot be measured for this prediction.';
 const map=Object.fromEntries(fields.map(field=>[field.key,field]));
 const rows=Object.entries(result.measurements||{}).filter(([key,value])=>map[key] && value!=null).map(([key,value])=>`<tr><td>${map[key].label}</td><td>${escapeHtml(value)} ${map[key].unit||''}</td></tr>`).join('');
 return `<article class="result-card"><p class="eyebrow">${completed?'Screening result':'AI request failed'}</p><h3>${completed?outcomeLabel(result.outcome):'No valid model result'}</h3>${completed?`<p class="muted">${date(result.createdAt)}</p>`:`<p class="form-error">${escapeHtml(result.failureReason)}. Contact the system administrator before submitting again.</p>`}<section class="single-accuracy" aria-label="Prediction accuracy"><p class="eyebrow">Accuracy</p><strong>${accuracy===null?'N/A':`${accuracy}%`}</strong><p class="muted small">${escapeHtml(accuracyNote)}</p></section>${notice(result.disclaimer||disclaimer)}<details><summary>View submitted measurements</summary><div class="table-scroll"><table class="data-table"><thead><tr><th>Measurement</th><th>Value</th></tr></thead><tbody>${rows}</tbody></table></div></details><div class="care-note"><h4>What to do next</h4><p>Bring this result and your laboratory report to a clinician. Discuss the recorded measurements and next steps with your clinician. Do not change medication based on this screening alone.</p></div></article>`;
}
async function history() {
 const data=await fetchPredictions(state.historyPage,state.historySize,state.historyPatient,state.filters);
 return intro('Assessment history',state.historyPatient?`Showing patient record ID ${state.historyPatient}`:'Your personal assessments and other records you can access.',state.historyPatient?'<button class="secondary" data-action="clear-filter">All accessible records</button>':'')+filterForm()+`<div class="panel"><div class="panel-head"><h3>${data.totalElements} matching screenings</h3><div class="row-actions"><label>Rows per page <select id="historySize">${[10,20,50,100].map(size=>`<option value="${size}" ${size===state.historySize?'selected':''}>${size}</option>`).join('')}</select></label><button class="secondary" data-action="export-history">Export CSV</button></div></div>${predictionTable(data.content)}${pager(data,'history')}</div>`;
}
async function detail(){const data=await fetchPrediction(state.predictionId);return intro('Screening detail',`Record ${data.patientCode}`, '<div class="row-actions"><button class="secondary" data-nav="history">← History</button><button class="primary" data-action="print">Print / Save PDF</button></div>')+resultCard(data);}
function batch(){
 return intro('Batch screening','Upload CSV or XLSX, maximum 5 MB and 1,000 data rows.')+
 notice('The patientId column must contain the numeric ID of a record you own. Fill all 13 measurements for each row. The wc/wbcc and rc/rbcc aliases are accepted. Add an optional Class column with known labels (0 = No CKD, 1 = CKD; English labels also accepted) to measure accuracy.')+
 `<div class="panel upload-panel"><div class="upload-icon">⇧</div><h3>Select a clinical data file</h3><p>Do not include names, phone numbers or addresses.</p><form id="batchForm"><label for="batchFile">CSV / XLSX file</label><input id="batchFile" name="file" type="file" accept=".csv,.xlsx" required><div class="row-actions"><button class="primary" type="submit">Process batch</button><button class="secondary" type="button" data-action="template">Download CSV template</button></div></form></div><div id="batchSlot">${state.batch?batchResult(state.batch):''}</div>`;
}
function batchResult(rows){
 const summary=summarizeBatchAccuracy(rows);
 const accuracy=summary.percent===null?'N/A':`${summary.percent.toFixed(1)}% (${summary.correct}/${summary.evaluated})`;
 return `<div class="panel"><div class="panel-head"><h3>Batch results</h3><button class="secondary" data-action="export-batch">Export CSV</button></div><p>${rows.length} rows · ${rows.filter(row=>row.prediction?.status==='COMPLETED').length} completed · ${rows.filter(row=>row.error||row.prediction?.status==='FAILED').length} failed</p><p><strong>Accuracy: ${accuracy}</strong></p><p class="muted small">Compared with the supplied Class labels on completed rows. Per-row 100% means correct and 0% means incorrect. N/A means there is no known label or no valid prediction. This is not prediction confidence.</p><div class="table-scroll"><table class="data-table"><thead><tr><th>Row</th><th>Status</th><th>Result / error</th><th>Accuracy</th></tr></thead><tbody>${rows.map(row=>{
  const value=rowAccuracy(row);
  return `<tr><td>${row.row}</td><td>${badge(row.prediction?.status||'INVALID',row.error?'failed':row.prediction?.status.toLowerCase())}</td><td>${row.error?escapeHtml(row.error):row.prediction.status==='FAILED'?escapeHtml(row.prediction.failureReason):outcomeLabel(row.prediction.outcome)}</td><td title="${row.expectedOutcome?`Reference: ${outcomeLabel(row.expectedOutcome)}`:'No reference label supplied'}">${value===null?'N/A':`${value}%`}</td></tr>`;
 }).join('')}</tbody></table></div></div>`;
}
function localInput(value) {
 if(!value)return '';const instant=new Date(value);return new Date(instant.getTime()-instant.getTimezoneOffset()*60000).toISOString().slice(0,16);
}
function filterForm(f=state.filters) {
 const select=(name,options)=>`<select name="${name}"><option value="">All</option>${options.map(([value,label])=>`<option value="${value}" ${f[name]===value?'selected':''}>${label}</option>`).join('')}</select>`;
 return `<form id="filterForm" class="panel record-form"><h3>Filter screenings</h3><div class="fields three"><label>From (inclusive)<input name="from" type="datetime-local" value="${localInput(f.from)}"></label><label>To (exclusive)<input name="to" type="datetime-local" value="${localInput(f.to)}"></label><label>Record code (exact)<input name="patientCode" maxlength="80" value="${escapeHtml(f.patientCode||'')}"></label><label>Result${select('outcome',[['CKD_RISK','CKD'],['NORMAL','No CKD']])}</label><label>Status${select('status',[['COMPLETED','Completed'],['FAILED','Failed (historical)']])}</label></div><p class="muted small">Times use your device timezone. Reports group dates in UTC. The end time is excluded.</p><div class="row-actions"><button type="submit" class="primary">Apply filters</button><button type="button" class="secondary" data-action="reset-filters">Reset filters</button></div></form>`;
}
function recentThirtyDays() {
 const now=new Date();const end=new Date(Date.UTC(now.getUTCFullYear(),now.getUTCMonth(),now.getUTCDate()+1));
 return {from:new Date(end.getTime()-30*86400000).toISOString(),to:end.toISOString()};
}
async function statistics() {
 if(state.statsFilters===null)state.statsFilters=recentThirtyDays();
 const stats=isAdmin()?(await fetchAdminStats(state.statsFilters)).predictions:await fetchStatistics(state.statsFilters);
 const rate=stats.riskPercentage==null?'—':`${stats.riskPercentage.toFixed(1)}%`;
 const maximum=Math.max(1,...stats.dailyUsage.map(day=>day.requests));
 const distribution=[['CKD',stats.ckdRisk],['No CKD',stats.normal]];
 return intro('Screening statistics','The last 30 days are selected initially. Change the time interval below.')+filterForm(state.statsFilters)+statsCards([['Screenings',stats.total,'Matching stored records'],['Completed',stats.completed,'Valid AI classifications'],['CKD',stats.ckdRisk,'Completed results with this label'],['No CKD',stats.normal,'Completed results with this label'],['CKD label proportion',rate,'Of completed results; not a personal risk score'],['Historical AI failures',stats.failed,'Previously stored failures']])+`<div class="panel"><h3>Classification distribution</h3>${stats.completed?distribution.map(([label,count])=>`<div class="distribution-row"><span>${label}</span><meter min="0" max="${stats.completed}" value="${count}" aria-label="${label}"></meter><strong>${count}</strong></div>`).join(''):empty('No completed screenings match these filters.')}</div><div class="panel"><h3>Activity by date (UTC)</h3>${stats.dailyUsage.length?`<div class="table-scroll"><table class="data-table report-table"><thead><tr><th>Date</th><th>Screenings</th><th>Activity</th></tr></thead><tbody>${stats.dailyUsage.map(day=>`<tr><td>${escapeHtml(day.date)}</td><td>${day.requests}</td><td><meter min="0" max="${maximum}" value="${day.requests}" aria-label="${escapeHtml(day.date)}: ${day.requests} screenings"></meter></td></tr>`).join('')}</tbody></table></div>`:empty('No screenings match these filters.')}</div>`;
}
async function health() {
 const data=await fetchAdminHealth();
 return intro('System health','Checks refresh every 30 seconds.','<button class="secondary" data-action="retry">Check again</button>')+`<div class="panel"><h3>Overall ${badge(data.status,data.status==='UP'?'completed':data.status==='DEGRADED'?'pending':'failed')}</h3><p>Checked ${date(data.checkedAt)} · ${data.responseTimeMs} ms</p><div class="table-scroll"><table class="data-table"><thead><tr><th>Component</th><th>Status</th><th>Response</th><th>Detail</th></tr></thead><tbody>${Object.entries(data.components).map(([name,item])=>`<tr><td>${escapeHtml(name)}</td><td>${badge(item.status,item.status==='UP'?'completed':'failed')}</td><td>${item.responseTimeMs} ms</td><td>${escapeHtml(item.detail||'')}${item.modelVersion?`Model: ${escapeHtml(item.modelVersion)}`:''}</td></tr>`).join('')}</tbody></table></div></div>`;
}
async function accounts(){
 const data=await fetchAccounts(state.accountPage);
 const rows=data.content.map(user=>{
  const pending=user.requestedUserType==='DOCTOR';const admin=user.role==='ADMIN';
  const actions=admin?'Configured admin':pending?`<button class="table-link" data-action="review" data-id="${user.id}" data-approved="true">Approve doctor</button><button class="table-link danger" data-action="review" data-id="${user.id}" data-approved="false">Reject application</button>`:`<select class="account-type" aria-label="Account type for ${escapeHtml(user.email)}"><option value="PATIENT" ${user.userType==='PATIENT'?'selected':''}>Patient</option><option value="DOCTOR" ${user.userType==='DOCTOR'?'selected':''}>Doctor</option></select><button class="table-link" data-action="save-type" data-id="${user.id}" data-current="${user.userType}">Save type</button><button class="table-link" data-action="enabled" data-id="${user.id}" data-enabled="${!user.enabled}">${user.enabled?'Disable':'Enable'}</button>`;
  return `<tr><td><strong>${escapeHtml(user.fullName)}</strong><br>${escapeHtml(user.email)}<br><small>ID: ${user.id}</small></td><td>${admin?'Admin':pending?'Doctor application':user.userType==='DOCTOR'?'Doctor':'Patient'}</td><td>${badge(pending?'Awaiting approval':user.enabled?'Active':'Disabled',pending?'pending':user.enabled?'completed':'failed')}</td><td><div class="row-actions">${actions}</div></td></tr>`;
 }).join('');
 return intro('Account administration','Approve doctor applications, manage access and account types.')+notice('Rejecting an application activates the account as a patient. A configured admin account cannot be changed here.')+`<div class="panel"><h3>${data.totalElements} accounts</h3><div class="table-scroll"><table class="data-table"><thead><tr><th>Account</th><th>Type</th><th>Status</th><th>Actions</th></tr></thead><tbody>${rows}</tbody></table></div>${pager(data,'accounts')}</div>`;
}
$('#content').addEventListener('change',event=>{
 if(event.target.id==='historySize'){state.historySize=Number(event.target.value);state.historyPage=0;navigate('history');}
 if(event.target.id==='recordSelect'){const select=event.target;state.selected={id:Number(select.value),patientCode:select.selectedOptions[0].textContent.split(' · ')[0],selfAssessment:!isDoctor()};}
});
$('#content').addEventListener('submit',async event=>{
 event.preventDefault();const form=event.target;if(!form.reportValidity())return;
 const button=form.querySelector('[type=submit]');const renderId=state.renderId;state.pending=true;busy(button,true);
 try {
  if(form.id==='filterForm'){
   if(state.view==='statistics')state.statsFilters=utcFilters(new FormData(form));else state.filters=utcFilters(new FormData(form));state.historyPage=0;state.pending=false;await navigate(state.view);
  } else if(form.id==='patientForm'){
   const values=new FormData(form);await createPatient({patientCode:values.get('patientCode').trim(),patientAccountId:values.get('patientAccountId')?Number(values.get('patientAccountId')):null});
   toast('Patient record created.');state.patientPage=0;state.pending=false;await navigate('patients');
  } else if(form.id==='predictionForm'){
   const values=new FormData(form);const expectedOutcome=values.get('referenceOutcome');const measurements=measurementsFromForm(values);const result=await createPrediction({...measurements,patientId:state.selected.id});
   if(['CKD_RISK','NORMAL'].includes(expectedOutcome))state.singleReferences[result.id]=expectedOutcome;
   if(renderId!==state.renderId)return;$('#resultSlot').innerHTML=resultCard(result);$('#resultSlot').scrollIntoView({behavior:'smooth'});toast(result.status==='COMPLETED'?'Result saved to history.':'Request saved with an AI failure. Check the error before retrying.',result.status!=='COMPLETED');
  } else if(form.id==='batchForm'){
   const file=form.elements.file.files[0];if(!file || !/\.(csv|xlsx)$/i.test(file.name) || file.size>5_000_000 || file.size===0)throw new Error('Select a nonempty CSV or XLSX file, maximum 5 MB.');
   const results=await createBatchPrediction(file);if(renderId!==state.renderId)return;
   state.batch=results;$('#batchSlot').innerHTML=batchResult(results);$('#batchSlot').scrollIntoView({behavior:'smooth'});toast('Batch processed. Review each row for errors.');
  }
 }catch(error){if(form.id==='predictionForm' && $('#resultSlot'))$('#resultSlot').innerHTML=`<div class="panel" role="alert">${empty(error.message)}</div>`;toast(error.message,true);}finally{state.pending=false;if(button.isConnected)busy(button,false);}
});
document.addEventListener('click',async event=>{
 const nav=event.target.closest('[data-nav]');if(nav){event.preventDefault();return navigate(nav.dataset.nav);}
 const button=event.target.closest('[data-action]');if(!button || state.pending)return;
 const action=button.dataset.action;
 try {
  if(action==='reset-filters'){if(state.view==='statistics')state.statsFilters=null;else state.filters={};state.historyPage=0;return navigate(state.view);}
  if(action==='print'){
   const details=[...document.querySelectorAll('#content details')];const opened=details.map(item=>item.open);details.forEach(item=>{item.open=true;});
   window.addEventListener('afterprint',()=>details.forEach((item,index)=>{item.open=opened[index];}),{once:true});window.print();return;
  }
  if(action==='export-history'){
   const blob=await exportPredictions({...state.filters,...(state.historyPatient?{patientId:state.historyPatient}:{})});downloadFile(blob,'screening-history.csv');return;
  }
  if(action==='export-batch'){
   const header=['row','id','patientCode','createdAt','status','outcome','classification','expectedClassification','accuracyPercent','error',...fields.map(field=>field.key),'disclaimer'];
   const rows=(state.batch||[]).map(row=>[row.row,row.prediction?.id,row.prediction?.patientCode,row.prediction?.createdAt,row.prediction?.status||'INVALID',row.prediction?.outcome,outcomeLabel(row.prediction?.outcome),outcomeLabel(row.expectedOutcome),rowAccuracy(row),row.error||row.prediction?.failureReason,...fields.map(field=>row.prediction?.measurements?.[field.key]),row.prediction?.disclaimer||disclaimer]);
   downloadFile(new Blob([csvDocument([header,...rows])],{type:'text/csv;charset=utf-8'}),'batch-results.csv');return;
  }
  if(action==='retry')return navigate(state.view);
  if(action==='detail'){state.predictionId=button.dataset.id;return navigate('detail');}
  if(action==='record-screen'){state.selected={id:Number(button.dataset.id),patientCode:button.dataset.code,selfAssessment:button.dataset.self==='true'};return navigate('screening');}
  if(action==='record-history'){state.historyPatient=button.dataset.id;state.historyPage=0;return navigate('history');}
  if(action==='clear-filter'){state.historyPatient='';state.historyPage=0;return navigate('history');}
  if(action==='page'){
   const page=Number(button.dataset.page);if(page<0)return;
   const keys={patients:'patientPage',selector:'selectorPage',history:'historyPage',accounts:'accountPage'};state[keys[button.dataset.kind]]=page;
   if(button.dataset.kind==='selector')state.selected=null;
   return navigate(state.view);
  }
  if(action==='template'){
   const link=document.createElement('a');link.href='sample-patients.csv';link.download='clinical-template.csv';link.click();return;
  }
  if(action==='review'){
   const approved=button.dataset.approved==='true';if(!confirm(approved?'Approve this account as a doctor?':'Reject the doctor application and activate it as a patient?'))return;
   await reviewDoctor(button.dataset.id,approved);toast('Application reviewed.');return navigate('accounts');
  }
  if(action==='enabled'){
   const enabled=button.dataset.enabled==='true';if(!confirm(`${enabled?'Enable':'Disable'} this account?`))return;
   await setAccountEnabled(button.dataset.id,enabled);toast('Account access updated.');return navigate('accounts');
  }
  if(action==='save-type'){
   const userType=button.closest('tr').querySelector('.account-type').value;if(userType===button.dataset.current)return;
   if(!confirm(`Change this account to ${userType.toLowerCase()}?`))return;
   await setAccountType(button.dataset.id,userType);toast('Account type updated.');return navigate('accounts');
  }
 }catch(error){toast(error.message,true);}
});
localStorage.removeItem('accessToken');
if(sessionStorage.getItem('accessToken'))showApp().catch(()=>logout());
