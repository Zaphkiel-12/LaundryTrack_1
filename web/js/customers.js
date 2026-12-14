views.Customers=()=>top('addCustomer','Add customer')+table(['Name','Mobile','Address','Actions'],
 db.customers.filter(c=>c.active&&match(c.name,c.mobile,c.address)).map(c=>[esc(c.name),esc(c.mobile),esc(c.address),
 btn('View','viewCustomer','customers',c)+btn('Edit','editCustomer','customers',c)+btn('Delete','delCustomer','customers',c)]));
Object.assign(act,{
 delCustomer(c){
  if(db.orders.some(o=>o.customer===c.name&&isActive(o)))return alert('This customer has an active order and cannot be deleted.');
  if(confirm('Delete '+c.name+'?'))c.active=false;
 }
});

// ---- Part 2 code ----
const goodMobile = m => /^09\d{9}$/.test(m);
Object.assign(act, {
 async addCustomer(){
 const v = await form('Add customer', {Name:'', Mobile:'', Address:''});
 if (!v) return;
 if (!goodMobile(v.Mobile)) return alert('Mobile must be 11 digits starting with 09.');
 db.customers.push({name:v.Name, mobile:v.Mobile, address:v.Address, active:true});
 },
 async editCustomer(c){
 const v = await form('Edit customer', {Mobile:c.mobile, Address:c.address});
 if (!v) return;
 if (!goodMobile(v.Mobile)) return alert('Mobile must be 11 digits starting with 09.');
 Object.assign(c, {mobile:v.Mobile, address:v.Address});
 },
 viewCustomer(c){
 const orders = db.orders.filter(o=>o.customer===c.name).map(o=>`<li>${o.no} ${tag(o.status)}</li>`).join('');
 show(c.name, `<p>${esc(c.mobile)}<br>${esc(c.address)}</p><ul>${orders || '<li>No orders yet.</li>'}</ul>`);
 }
});
