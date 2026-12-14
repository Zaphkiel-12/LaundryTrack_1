views.Dashboard=()=>{
 const c=(t,n)=>`<div class="card"><small>${t}</small><strong>${n}</strong></div>`;
 return '<div class="grid">'
  +c('Active orders',db.orders.filter(isActive).length)
  +c('Ready for pickup',db.orders.filter(o=>o.status==='READY').length)
  +c('Unpaid orders',db.orders.filter(o=>o.pay==='UNPAID'&&o.status!=='CANCELLED').length)
  +c('Low stock items',db.inventory.filter(i=>i.stock<=i.reorder).length)+'</div>';
};

// ---- Part 8 code ----
const listCard = (title, rows) => `<div class="card"><b>${title}</b><br>${rows.join('<br>') || 'None.'}</div>`;
const countCards = views.Dashboard;
views.Dashboard = () => countCards() + '<br><div class="grid">'
 + listCard('Low stock', db.inventory.filter(i=>i.stock<=i.reorder).map(i=>`${esc(i.item)}: ${i.stock} ${esc(i.unit)}`))
 + listCard('Recent orders', db.orders.slice(-5).reverse().map(o=>`${o.no} ${tag(o.status)}`))
 + '</div>';
