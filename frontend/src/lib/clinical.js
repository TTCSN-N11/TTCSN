const yesNo = [['yes', 'Yes'], ['no', 'No']];
const cells = [['normal', 'Normal'], ['abnormal', 'Abnormal']];
const urineLevels = [0, 1, 2, 3, 4, 5].map(value => [value, value]);

export const groups = [
 {title:'Vital signs',fields:[{key:'bp',label:'Diastolic blood pressure',unit:'mmHg',min:20,max:200}]},
 {title:'Urinalysis',fields:[
  {key:'sg',label:'Specific gravity',options:['1.005','1.010','1.015','1.020','1.025'].map(value=>[value,value]),numeric:true},
  {key:'al',label:'Albumin',options:urineLevels,numeric:true},
  {key:'su',label:'Urine sugar',options:urineLevels,numeric:true},
  {key:'rbc',label:'Red blood cells',options:cells}
 ]},
 {title:'Blood analysis',fields:[
  {key:'bu',label:'Blood urea',unit:'mg/dL',min:0,max:500},
  {key:'sc',label:'Serum creatinine',unit:'mg/dL',min:0,max:50},
  {key:'sod',label:'Sodium',unit:'mEq/L',min:100,max:180},
  {key:'pot',label:'Potassium',unit:'mEq/L',min:1,max:10},
  {key:'hemo',label:'Hemoglobin',unit:'g/dL',min:0,max:25},
  {key:'wc',label:'White blood cell count',unit:'cells/cumm',min:0,max:100000},
  {key:'rc',label:'Red blood cell count',unit:'million/cmm',min:0,max:10}
 ]},
 {title:'Medical history',fields:[{key:'htn',label:'Hypertension',options:yesNo}]}
];
export const fields = groups.flatMap(group => group.fields);
export const disclaimer='Hệ thống sử dụng Trí tuệ nhân tạo hỗ trợ sàng lọc, kết quả không thay thế hoàn toàn chỉ định và chẩn đoán chính thức từ Bác sĩ chuyên khoa Thận';

export function measurementsFromForm(formData) {
 const result = {};
 for (const field of fields) {
  const raw = String(formData.get(field.key) ?? '').trim();
  if (!raw) throw new Error(`Enter a value for ${field.label}.`);
  if (field.options && !field.options.some(([value]) => String(value) === raw)) {
   throw new Error(`Invalid value for ${field.label}.`);
  }
  if (field.options && !field.numeric) {
   result[field.key] = raw;
   continue;
  }
  const value = Number(raw);
  if (!Number.isFinite(value) || (!field.options && (value < field.min || value > field.max))) {
   throw new Error(`Invalid value for ${field.label}.`);
  }
  result[field.key] = value;
 }
 return result;
}

export function canScreen(user,record) {return user?.role==='USER' && (user.userType==='DOCTOR' || record?.selfAssessment===true);}

// General educational references, reviewed 2026-10-19. These are not validation rules or personalized targets.
export const references={
 sg:{text:'General reference: 1.005–1.030; the model accepts only its five listed categories.',url:'https://medlineplus.gov/ency/article/003608.htm'},
 al:{text:'Usual urine reference: protein not detected. Enter the recorded 0–5 category.',url:'https://medlineplus.gov/ency/article/003579.htm'},
 su:{text:'Usual urine reference: glucose not detected. Enter the recorded 0–5 category.',url:'https://medlineplus.gov/ency/article/003579.htm'},
 sc:{text:'General adult reference: men 0.7–1.3; women 0.5–0.95 mg/dL.',url:'https://medlineplus.gov/ency/article/003475.htm'},
 sod:{text:'General reference: 135–145 mEq/L.',url:'https://medlineplus.gov/ency/article/003481.htm'},
 pot:{text:'General reference: 3.7–5.2 mEq/L.',url:'https://medlineplus.gov/ency/article/003484.htm'},
 hemo:{text:'General adult reference: men 13.8–17.2; women 12.1–15.1 g/dL.',url:'https://medlineplus.gov/ency/article/003645.htm'},
 wc:{text:'General reference: 4,500–11,000 cells/cumm (per microliter).',url:'https://medlineplus.gov/ency/article/003643.htm'},
 rc:{text:'General reference: men 4.2–5.7; women 3.8–5.1 million/cumm.',url:'https://medlineplus.gov/ency/article/003644.htm'}
};
