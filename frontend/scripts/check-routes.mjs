import assert from 'node:assert/strict';

const base=process.env.RENAL_BASE_URL || 'http://localhost:5173';
for(const path of ['/bootstrap.js','/app.js','/api/auth.js','/api/client.js','/api/patients.js','/api/predictions.js','/api/admin.js']) {
 const response=await fetch(new URL(path,base));
 assert.equal(response.status,200,`${path} must be served without backend authentication`);
 assert.match(response.headers.get('content-type')||'',/javascript/,`${path} must have a JavaScript content type`);
 assert.doesNotMatch(await response.text(),/^\s*<!doctype html/i,`${path} must not return the HTML fallback`);
}
const protectedApi=await fetch(new URL('/api/auth/me',base));
assert.equal(protectedApi.status,401,'Backend API endpoints must still enforce authentication');
console.log('Static module routing and protected API proxy verified.');
