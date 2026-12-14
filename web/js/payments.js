views.Payments=()=>top()+table(['Order','Customer','Total','Payment','Actions'],
 db.orders.filter(o=>o.status!=='CANCELLED'&&match(o.no,o.customer,o.receipt||'')).map(o=>[o.no,esc(o.customer),peso(o.total),tag(o.pay),
 o.pay==='PAID'?btn('Receipt','receipt','orders',o)+btn('Mark unpaid','unpay','orders',o):btn('Record payment','pay','orders',o)]));

// ---- Part 6 code ----
Object.assign(act, {
 async pay(o){
 const v = await form('Record payment '+o.no, {Amount:o.total});
 if (!v) return;
 if (Number(v.Amount)!==o.total) return alert('Amount must equal the total.');
 Object.assign(o, {pay:'PAID', receipt:'OR-2026-'+o.no.slice(-5), paid:now()});
 },
 async unpay(o){
 const v = await form('Mark unpaid', {Reason:''});
 if (v) Object.assign(o, {pay:'UNPAID', unpaidReason:v.Reason});
 },
 receipt(o){
 show('Receipt '+o.receipt, `<p>Order: ${o.no}<br>Customer: ${esc(o.customer)}<br>Service: ${esc(o.service)}<br>
 Quantity: ${o.qty}<br>Total: \u20b1${o.total}<br>Amount paid: \u20b1${o.total}<br>Method: Cash<br>Date: ${o.paid}</p>`);
 }
});
