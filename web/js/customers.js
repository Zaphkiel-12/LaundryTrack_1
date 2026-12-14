views.Customers=()=>top('addCustomer','Add customer')+table(['Name','Mobile','Address','Actions'],
 db.customers.filter(c=>c.active&&match(c.name,c.mobile,c.address)).map(c=>[esc(c.name),esc(c.mobile),esc(c.address),
 btn('View','viewCustomer','customers',c)+btn('Edit','editCustomer','customers',c)+btn('Delete','delCustomer','customers',c)]));

// ---- Part 2 code (now calls the API) ----
const goodMobile = m => /^09\d{9}$/.test(m);
Object.assign(act, {
 async addCustomer(){
 const v = await form('Add customer', {Name:'', Mobile:'', Address:''});
 if (!v) return;
 if (!goodMobile(v.Mobile)) return alert('Mobile must be 11 digits starting with 09.');
 await api('POST','customers',{name:v.Name, mobile:v.Mobile, address:v.Address});
 },
 async editCustomer(c){
 const v = await form('Edit customer', {Mobile:c.mobile, Address:c.address});
 if (!v) return;
 if (!goodMobile(v.Mobile)) return alert('Mobile must be 11 digits starting with 09.');
 await api('PUT','customers/'+c.id,{mobile:v.Mobile, address:v.Address});
 },
 viewCustomer(c){
 const orders = db.orders.filter(o=>o.customer===c.name).map(o=>`<li>${o.no} ${tag(o.status)}</li>`).join('');
 show(c.name, `<p>${esc(c.mobile)}<br>${esc(c.address)}</p><ul>${orders || '<li>No orders yet.</li>'}</ul>`);
 },
 async delCustomer(c){
 if (!confirm('Delete '+c.name+'?')) return;
 await api('DELETE','customers/'+c.id);   // the server blocks it while there is an active order
 }
});
