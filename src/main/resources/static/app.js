const search=document.getElementById('search'),sort=document.getElementById('sort'),list=document.getElementById('list');
if(search)search.oninput=()=>document.querySelectorAll('.item').forEach(e=>e.style.display=e.textContent.toLowerCase().includes(search.value.toLowerCase())?'':'none');
if(sort){const original=[...list.children];sort.onchange=()=>{const d=+sort.value;const items=d?[...original].sort((a,b)=>d*(a.dataset.price-b.dataset.price)):original;list.append(...items);};}
