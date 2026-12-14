views.Inventory=()=>top('addItem','Add item')+table(['Item','Stock','Unit','Level','Actions'],
 db.inventory.filter(i=>match(i.item,i.unit)).map(i=>[esc(i.item),i.stock,esc(i.unit),i.stock<=i.reorder?'<b class="LOW">LOW</b>':'Good',
 btn('Update stock','stock','inventory',i)+btn('Record usage','use','inventory',i)]));

// ---- Part 7 code (now calls the API) ----
const whole = v => v!=='' && Number.isInteger(Number(v)) && Number(v)>=0;
Object.assign(act, {
 async addItem(){
 const v = await form('Add item', {Item:'', Unit:'', Quantity:'', Reorder:''});
 if (!v) return;
 if (!whole(v.Quantity) || !whole(v.Reorder)) return alert('Use whole numbers, 0 or more.');
 await api('POST','inventory',{item:v.Item, unit:v.Unit, quantity:Number(v.Quantity), reorder:Number(v.Reorder)});
 },
 async stock(i){
 const v = await form('Update stock', {Quantity:i.stock});
 if (!v) return;
 if (!whole(v.Quantity)) return alert('Use whole numbers, 0 or more.');
 await api('PUT','inventory/'+i.id+'/stock',{quantity:Number(v.Quantity)});
 },
 async use(i){
 const v = await form('Record usage', {Quantity:'', Date:new Date().toLocaleDateString()});
 if (!v) return;
 const n = Number(v.Quantity);
 if (!whole(v.Quantity) || n===0) return alert('Enter a quantity above 0.');
 if (n>i.stock) return alert('Not enough stock.');
 await api('POST','inventory/'+i.id+'/use',{quantity:n, date:v.Date});
 }
});
