views.Services=()=>top('addService','Add service')+table(['Service','Unit','Price','Actions'],
 db.services.filter(s=>s.active&&match(s.name,s.unit)).map(s=>[esc(s.name),s.unit,peso(s.price),
 btn('Edit','editService','services',s)+btn('Delete','delService','services',s)]));

// ---- Part 3 code (now calls the API) ----
Object.assign(act, {
 async addService(){
 const v = await form('Add service', {Name:'', Unit:['kg','piece'], Price:''});
 if (!v) return;
 if (!(Number(v.Price)>0)) return alert('Price must be above 0.');
 await api('POST','services',{name:v.Name, unit:v.Unit, price:Number(v.Price)});
 },
 async editService(s){
 const units = [s.unit, s.unit==='kg' ? 'piece' : 'kg'];
 const v = await form('Edit service', {Name:s.name, Unit:units, Price:s.price});
 if (!v) return;
 if (!(Number(v.Price)>0)) return alert('Price must be above 0.');
 await api('PUT','services/'+s.id,{name:v.Name, unit:v.Unit, price:Number(v.Price)});
 },
 async delService(s){
 if (!confirm('Delete '+s.name+'?')) return;
 await api('DELETE','services/'+s.id);
 }
});
