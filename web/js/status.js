views.Status=()=>top()+table(['Order','Customer','Status','Progress','Actions'],
 myOrders().filter(o=>match(o.no,o.customer,o.status)).map(o=>{
  const i=Math.max(0,flow.indexOf(o.status)), pct=o.status==='CANCELLED'?0:Math.round(i/(flow.length-1)*100);
  return [o.no,esc(o.customer),tag(o.status),`<div class="bar"><span style="width:${pct}%"></span></div>`,
  (admin&&isActive(o)?btn('Move to '+flow[i+1],'next','orders',o):'')+btn('History','history','orders',o)];}));

// ---- Part 5 code (now calls the API) ----
Object.assign(act, {
 async next(o){ await api('POST','orders/'+o.id+'/next'); },
 history(o){
 const lines = o.history.map(h=>`<li>${esc(h)}</li>`).join('');
 show(o.no, `<p>Current status: ${tag(o.status)}</p><ul>${lines || '<li>Received. No changes yet.</li>'}</ul>`);
 }
});
