views.Orders=()=>top('addOrder','Create order')+table(['Order','Customer','Service','Qty','Total','Status','Actions'],
 myOrders().filter(o=>match(o.no,o.customer,o.service,o.status)).map(o=>[o.no,esc(o.customer),esc(o.service),o.qty,peso(o.total),tag(o.status),
 btn('Track','history','orders',o)+(o.status==='RECEIVED'?btn('Edit','editOrder','orders',o)+btn('Cancel','cancel','orders',o):'')]));

// ---- Part 4 code ----
const itemsOf = o => o.items || [{name:o.service, qty:o.qty, price:o.total/o.qty}];
const sum = list => list.reduce((t,i)=>t+i.qty*i.price, 0);
Object.assign(act, {
 async addOrder(){
 const list = db.services.filter(s=>s.active), items = [];
 let customer = me;
 do {
 const fields = {};
 if (admin && !items.length) fields.Customer = db.customers.filter(c=>c.active).map(c=>c.name);
 fields.Service = list.map(s=>s.name);
 fields.Quantity = '';
 const v = await form('Create order', fields);
 if (!v) return;
 const s = list.find(x=>x.name===v.Service), qty = Number(v.Quantity);
 if (!(qty>0)) return alert('Enter a quantity above 0.');
 customer = v.Customer || customer;
 items.push({name:s.name, qty, price:s.price});
 } while (confirm('Add another service?'));
 if (!confirm(`Estimated total: \u20b1${sum(items)}. Place order?`)) return;
 db.orders.push({no:'LT-2026-'+String(db.orders.length+1).padStart(5,'0'), customer, items,
 service:items.map(i=>i.name).join(', '), qty:items.reduce((t,i)=>t+i.qty,0), total:sum(items),
 status:'RECEIVED', pay:'UNPAID', history:[]});
 },
 async editOrder(o){
 const items = itemsOf(o).map(i=>({...i}));
 for (const i of items) {
 const v = await form('Edit '+o.no, {[i.name]:i.qty});
 if (!v) return;
 if (!(Number(v[i.name])>0)) return alert('Enter a quantity above 0.');
 i.qty = Number(v[i.name]);
 }
 Object.assign(o, {items, qty:items.reduce((t,i)=>t+i.qty,0), total:sum(items)});
 },
 async cancel(o){
 const v = await form('Cancel '+o.no, {Reason:''});
 if (!v) return;
 o.status = 'CANCELLED';
 o.history.push(`CANCELLED, ${now()}: ${v.Reason}`);
 }
});
