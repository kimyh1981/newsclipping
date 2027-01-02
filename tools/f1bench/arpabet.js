// 영어 발음 기호(CMU 발음사전의 ARPAbet) → 한글 (외래어 표기법 표 1과 제3장 제1절). 약한 모음은 철자를 보고 고른다.
// 2027-01-02: 철자만 보고 읽던 이름(David 다비드, Office 오파이크, Grady 그라디)을 실제 소리로 읽으려고 만들었다. tools/foreign-table.js가 쓴다
'use strict';
const ON='ㄱㄲㄴㄷㄸㄹㅁㅂㅃㅅㅆㅇㅈㅉㅊㅋㅌㅍㅎ',VO='ㅏㅐㅑㅒㅓㅔㅕㅖㅗㅘㅙㅚㅛㅜㅝㅞㅟㅠㅡㅢㅣ',CO=' ㄱㄲㄳㄴㄵㄶㄷㄹㄺㄻㄼㄽㄾㄿㅀㅁㅂㅄㅅㅆㅇㅈㅊㅋㅌㅍㅎ';
const syl=(o,v,c=' ')=>String.fromCharCode(0xac00+(ON.indexOf(o)*21+VO.indexOf(v))*28+CO.indexOf(c));
const V={AA:'ㅏ',AE:'ㅐ',AO:'ㅗ',EH:'ㅔ',ER:'ㅓ',IH:'ㅣ',IY:'ㅣ',UH:'ㅜ',UW:'ㅜ',AW:'ㅏㅜ',AY:'ㅏㅣ',EY:'ㅔㅣ',OW:'ㅗ',OY:'ㅗㅣ',AH:'ㅓ'};
const C={B:'ㅂ',CH:'ㅊ',D:'ㄷ',DH:'ㄷ',F:'ㅍ',G:'ㄱ',HH:'ㅎ',JH:'ㅈ',K:'ㅋ',L:'ㄹ',M:'ㅁ',N:'ㄴ',NG:'ㅇ',P:'ㅍ',R:'ㄹ',S:'ㅅ',SH:'ㅅ',T:'ㅌ',TH:'ㅅ',V:'ㅂ',W:'W',Y:'Y',Z:'ㅈ',ZH:'ㅈ'};
const Y={ㅏ:'ㅑ',ㅓ:'ㅕ',ㅗ:'ㅛ',ㅜ:'ㅠ',ㅔ:'ㅖ',ㅐ:'ㅒ'},W={ㅏ:'ㅘ',ㅓ:'ㅝ',ㅔ:'ㅞ',ㅣ:'ㅟ',ㅐ:'ㅙ',ㅗ:'ㅝ',ㅜ:'ㅜ'},SHV={ㅏ:'ㅑ',ㅓ:'ㅕ',ㅗ:'ㅛ',ㅜ:'ㅠ',ㅔ:'ㅖ',ㅐ:'ㅒ'};
/** 철자의 모음 덩이를 차례로 (소리 안 나는 끝 e는 뺀다) */
function groups(w){let s=w.toLowerCase();const g=[];const re=/[aeiouy]+/g;let m;while((m=re.exec(s)))g.push({t:m[0],at:m.index});if(g.length>1){const l=g[g.length-1];if(l.t==='e'&&l.at===s.length-1)g.pop();}return g;}
function han(word,ph){const P=ph.map(p=>({p:p.replace(/\d/,''),s:/\d/.test(p)?p.slice(-1):''}));const nv=P.filter(x=>x.s!=='').length;let g=groups(word);{let k=0;while(g.length<nv&&k<g.length){const m=/^(i|e|u|o|y)([aeou].*)$/.exec(g[k].t);if(m&&!/^(ea|ee|oo|ou|ie|ei|eu|oe|oa|ue)$/.test(g[k].t)){g.splice(k,1,{t:m[1],at:g[k].at},{t:m[2],at:g[k].at+1});k++;}k++;}}const oOnly=/o/.test(word)&&!/a/.test(word);
 const weak=(k)=>{const t=g.length===nv?g[k].t:null;if(!t){return k===nv-1&&/a$/.test(word)?'ㅏ':'ㅓ'}return {a:'ㅓ',e:'ㅓ',i:'ㅣ',o:'ㅓ',u:'ㅓ',y:'ㅣ',io:'ㅓ',ai:'ㅔ',ou:'ㅓ',ea:'ㅓ',ie:'ㅓ',ia:'ㅓ'}[t]||'ㅓ'};
 const last=word.toLowerCase();const out=[];let vk=0;
 for(let i=0;i<P.length;i++){let x=P[i],o='ㅇ',pre='';
  if(x.s===''){const n=P[i+1];
   if(n&&n.s!==''){o=C[x.p];pre=x.p;i++;x=n;}
   else if((x.p==='W'||x.p==='Y')){out.push(syl('ㅇ',x.p==='W'?'ㅜ':'ㅣ'));continue;}
   else if(n&&n.p==='Y'&&P[i+2]&&P[i+2].s!==''&&x.p!=='Y'&&!/^u|^ew|^eu|^ue/.test((g.length===nv&&g[vk]||{t:'i'}).t)&&!/^(UW|UH)$/.test(P[i+2].p)){ P.splice(i+1,1,{p:'IH',s:'1',y:1}); i--; continue; }
   else if(n&&n.p==='Y'&&P[i+2]&&P[i+2].s!==''&&x.p!=='Y'){ // 자음+y+모음: 뮤, 큐
     o=C[x.p];pre='CY';i+=2;x=P[i];}
   else if(n&&n.p==='W'&&P[i+2]&&P[i+2].s!==''&&/^(K|G|HH)$/.test(x.p)){o=C[x.p];pre='CW';i+=2;x=P[i];}
   else if(!n&&x.p==='Z'&&/[^dz]s$/.test(word.toLowerCase())){out.push('스');continue;}
   else if(n&&!P[i+2]&&x.p==='T'&&n.p==='S'){out.push('츠');i++;continue;}
   else if(n&&!P[i+2]&&x.p==='D'&&n.p==='Z'){out.push('즈');i++;continue;}
   else{ // 홀로 선 자음
     const c=C[x.p];
     if(x.p==='L'&&P[i+1]){out.push(syl('ㄹ','ㅡ'));continue;}
     out.push(syl(c,/^(CH|JH|ZH)$/.test(x.p)?'ㅣ':x.p==='SH'?(P[i+1]?'ㅠ':'ㅣ'):'ㅡ'));continue;}
  }
  // 모음
  if(x.y){const pc=P[i-1].p;if(pc==='L'&&out.length){const p=out[out.length-1];if((p.charCodeAt(0)-0xac00)%28===0)out[out.length-1]=String.fromCharCode(p.charCodeAt(0)+8);}out.push(syl(o,'ㅣ'));continue;}
  let base=x.p==='AH'&&x.s==='0'?weak(vk):V[x.p];
  const t=g.length===nv?g[vk].t:'';
  if(x.p==='AH'&&x.s==='0'&&/a$/.test(t)&&(vk===0||vk===nv-1||1))base=(vk===nv-1&&/ah?$/.test(last)||vk===0&&/^a[^bcdfglmnprst]?[a-z]?/.test(last)&&g[0].at===0)?'ㅏ':base;
  if(x.p==='AA'&&(/^o/.test(t)||!t&&oOnly))base='ㅗ'; // college 콜, 표기법은 영국 소리 [ɔ]를 따른다
  if(x.p==='IH'&&x.s==='0'&&t==='e'&&vk>0)base='ㅣ';
  if(x.p==='IH'&&x.s==='0'&&t==='a')base='ㅣ';
  if(x.p==='ER')base='ㅓ';
  if(x.p==='AH'&&x.s==='0'&&/es$/.test(last)&&i===P.length-2&&P[i+1].p==='Z')base='ㅣ'; // traces 트레이시스
  const nx=P[i+1],nn=P[i+2],end=!(nn&&nn.s!=='');
  if(x.p==='AH'&&x.s==='0'&&nx&&nx.p==='N'&&end&&/^[sdtz]$/i.test(pre)&&!/land|ment|tant|dant|dent|tent|sent/.test(last)&&/^(o|e|ai)$/.test(t)&&!(pre==='T'&&t==='o'))base='ㅡ';
  if(x.p==='AH'&&x.s==='0'&&nx&&nx.p==='L'&&end&&(t===''||/l(e|es|ed)?$|ael$/.test(last)&&!/al[a-z]{0,2}$|[^a]el$|[iou]l$/.test(last)||/ael$/.test(last)))base='ㅡ';
  if(x.p==='AH'&&/land$/.test(last)&&vk===nv-1)base='ㅐ';
  if(x.p==='AH'&&x.s==='0'&&pre==='JH'&&/^u/.test(t)){base='ㅠ';o='ㄷ';}
  if(x.p==='UW'&&/^(N|D|T)$/.test(pre)&&/^(u|ew|eu|ue)/.test(t))base='ㅠ';
  if(/^(AA|AO|AH)$/.test(x.p)&&(pre==='W'||pre==='CW')&&/^a/.test(t)&&x.s!=='0')base='ㅗ';
  vk++;
  let vs=[...base];const rAfter=P[i+1]&&P[i+1].p==='R'&&!(P[i+2]&&P[i+2].s!=='');
  if(pre==='CY'||pre==='Y')vs[0]=Y[vs[0]]||vs[0];if(pre==='CW'||pre==='W')vs[0]=W[vs[0]]||vs[0];if(pre==='SH'&&SHV[vs[0]])vs[0]=SHV[vs[0]];
  if(pre==='Y'||pre==='W')o='ㅇ';
  if(pre==='Y'&&out.length){ // 받침 ㄹ·ㄴ 뒤의 y: 윌리엄, 대니얼, 밸류, 메뉴
    const q=out[out.length-1],code=q.charCodeAt(0),k=(code-0xac00)%28,sp=(g.length===nv&&g[vk-1]||{t:'i'}).t,sep=(k===8||k===4)&&!/^(UW|UH)$/.test(x.p)&&!/^(u|ew|eu)/.test(sp);
    let oo='ㅇ';if(k===8)oo='ㄹ';else if(k===4){oo='ㄴ';out[out.length-1]=String.fromCharCode(code-4);}
    if(sep){out.push(syl(oo,'ㅣ'));vs=[...base];}else o=oo;}
  if(pre==='L'||pre==='CY'&&o==='ㄹ'){if(out.length){const p=out[out.length-1];const k=(p.charCodeAt(0)-0xac00)%28;if(k===0)out[out.length-1]=String.fromCharCode(p.charCodeAt(0)+CO.indexOf('ㄹ'));}}
  if(pre==='NG'){o='ㅇ';if(out.length){const p=out[out.length-1];if((p.charCodeAt(0)-0xac00)%28===0)out[out.length-1]=String.fromCharCode(p.charCodeAt(0)+CO.indexOf('ㅇ'));}}
  let c=' ';
  if(x.p==='ER'&&P[i+1]&&P[i+1].s!==''){// 모음 앞 ER: 러리
    P.splice(i+1,0,{p:'R',s:''});}
  else if(rAfter){i++;// 모음 뒤 r은 안 읽는다. ea/ee/ai+r은 어
    if(/^(IH|IY|EH|UH|AY|AW|UW)$/.test(x.p)&&!(P[i+1]))vs.push('ㅓ');else if(/^(IH|IY|EH|UH)$/.test(x.p))vs.push('ㅓ');}
  const long=/^(IY|UW|ER|EY|AY|OW|AW|OY)$/.test(x.p)||rAfter||(x.p==='AO'&&/^(a|au|aw|oa|ou)/.test(t))||x.p==='AA'&&!/^o/.test(t);
  const n1=P[i+1],n2=P[i+2];
  if(n1&&n1.s===''&&!(n2&&n2.s!=='')&&!(n2&&(n2.p==='Y'||n2.p==='W')&&P[i+3]&&P[i+3].s!==''&&!/^(M|N|NG|L)$/.test(n1.p))){
   if(/^(M|N|NG|L)$/.test(n1.p)){c={M:'ㅁ',N:'ㄴ',NG:'ㅇ',L:'ㄹ'}[n1.p];i++;}
   else if(/^(P|T|K)$/.test(n1.p)&&!long&&!(n1.p==='T'&&n2&&n2.p==='S'&&!P[i+3])&&!(n2&&/^(L|R|M|N)$/.test(n2.p)&&true)){c={P:'ㅂ',T:'ㅅ',K:'ㄱ'}[n1.p];i++;}
  }
  for(let q=0;q<vs.length;q++)out.push(syl(q?'ㅇ':o,vs[q],q===vs.length-1?c:' '));
 }
 return out.join('');}
module.exports = { han };
