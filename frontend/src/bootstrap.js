// Keep the form inactive until its submit handler is available. A module-load
// failure must never fall back to putting login credentials into a query string.
const error=document.querySelector('#authError');
import('./app.js').then(()=>{
 error.textContent='';
 document.querySelector('#authSubmit').disabled=false;
 document.querySelector('#authToggle').disabled=false;
}).catch(()=>{
 error.textContent='Cannot load sign-in. Reload the page and try again.';
});
