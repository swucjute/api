const deck=document.getElementById('deck');
const cards=[...deck.querySelectorAll('.card')];
const dots=[...document.querySelectorAll('.nav button')];
let current=0;
const show=i=>{current=Math.max(0,Math.min(cards.length-1,i));cards[current].scrollIntoView({behavior:matchMedia('(prefers-reduced-motion: reduce)').matches?'auto':'smooth',block:'nearest',inline:'center'});};
dots.forEach((d,i)=>d.addEventListener('click',()=>show(i)));
const io=new IntersectionObserver(es=>{es.forEach(e=>{if(e.isIntersecting){current=cards.indexOf(e.target);dots.forEach((d,j)=>{d.classList.toggle('on',j===current);d.setAttribute('aria-current',j===current?'true':'false');});}})},{root:deck,threshold:.6});
cards.forEach(c=>io.observe(c));
document.addEventListener('keydown',e=>{if(e.key==='ArrowRight'){e.preventDefault();show(current+1);}if(e.key==='ArrowLeft'){e.preventDefault();show(current-1);}});
const fit=()=>cards.forEach(card=>{
 const box=card.querySelector('.content'),text=[...box.querySelectorAll('h1,h2,p,li')];
 text.forEach(el=>el.style.removeProperty('font-size'));
 const art=card.querySelector('.art'),footer=card.querySelector('.foot');
 const limit=()=>Math.min(box.getBoundingClientRect().bottom,art?art.getBoundingClientRect().top-8:footer.getBoundingClientRect().top-6);
 const bottom=()=>Math.max(...[...box.children].map(el=>el.getBoundingClientRect().bottom));
 let n=0;while(bottom()>limit()+1&&n++<48){text.forEach(el=>{const size=parseFloat(getComputedStyle(el).fontSize);el.style.fontSize=Math.max(11,size-1)+'px';});}
});
if(document.fonts)document.fonts.ready.then(fit);else fit();
addEventListener('resize',fit);
