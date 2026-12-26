(()=>{
'use strict';
if(window.__lumeLoaded)return;
Object.defineProperty(window,'__lumeLoaded',{value:true});
const options=__OPTIONS__;
const yt=/(^|\.)youtube\.com$/.test(location.hostname);
if(options.strict&&!yt){
 try{Object.defineProperty(window,'open',{value:()=>null,configurable:false,writable:false})}catch(_){}
 if(window===top){
  const nativeSubmit=HTMLFormElement.prototype.submit;
  HTMLFormElement.prototype.submit=function(){
   if(new URL(this.action||location.href,document.baseURI).origin!==location.origin||!navigator.userActivation?.isActive)return;
   return nativeSubmit.call(this);
  };
  const cancel=e=>{e.preventDefault();e.stopImmediatePropagation()};
  addEventListener('click',e=>{
   const link=e.composedPath().find(n=>n?.matches?.('a[href],area[href]'));
   if(!link)return;
   if(!e.isTrusted||/^javascript:/i.test(link.href)){cancel(e);return}
   if(String(link.target).toLowerCase()==='_blank')link.target='_self';
  },true);
  addEventListener('submit',e=>{
   if(!e.isTrusted||!navigator.userActivation?.isActive){cancel(e);return}
   if(String(e.target.target).toLowerCase()==='_blank')e.target.target='_self';
  },true);
  if(window.navigation)navigation.addEventListener('navigate',e=>{
   if(!e.cancelable||e.destination.sameDocument||e.navigationType==='traverse'||e.navigationType==='reload'||e.userInitiated)return;
   cancel(e);
  },true);
 }
}
let css='';
if(options.clean)css+='ins.adsbygoogle, [id^="div-gpt-ad-"],iframe[src*=".doubleclick.net/"],[data-ad-slot],.ad-container,.advertisement,.ad-banner{display:none!important}';
if(options.widgets)css+='#intercom-container,.intercom-lightweight-app,#tawkchat-container,#hubspot-messages-iframe-container,.crisp-client,iframe[src*="challenges.zendesk.com/widget"],iframe[src*="widget.intercom.io"]{display:none!important}';
if(options.promos)css+='.smartbanner,.app-install-banner,.open-in-app-banner,[data-testid="app-banner"],#smart-app-banner{display:none!important}';
if(options.banners)css+='#onetrust-banner-sdk,.cc-window,.cookie-banner,#cookie-notice,#CybotCookiebotDialog{display:none!important}';
if(yt&&options.focus)css+='ytm-reel-shelf-renderer,ytd-reel-shelf-renderer,ytm-shorts-lockup-view-model,ytm-shorts-lockup-view-model-v2,ytd-rich-section-renderer:has(ytd-reel-shelf-renderer){display:none!important}';
if(yt&&options.video){
 css+='ytm-ad-slot-view-model,ytd-ad-slot-view-model,ytm-promoted-video-view-model,ytm-in-feed-ad-layout-renderer,ytm-promoted-sparkles-text-search-renderer,ytd-promoted-sparkles-text-search-renderer,ytm-player-legacy-desktop-watch-ads-renderer,ytd-companion-slot-renderer,ytm-promoted-sparkles-web-renderer,ytm-ad-slot-renderer,ytm-promoted-video-renderer,ytm-companion-ad-renderer,ytm-display-ad-renderer,ytd-promoted-sparkles-web-renderer,ytd-ad-slot-renderer,ytd-display-ad-renderer,ytd-promoted-video-renderer,ytd-in-feed-ad-layout-renderer,#masthead-ad,#player-ads,.ytp-ad-overlay-container,.ytp-ad-image-overlay,.ytp-ad-text-overlay,.ytp-ad-player-overlay-instream-info,.ytp-paid-content-overlay-text{display:none!important}';
 const adKeys=['adPlacementRenderer','adSlotMetadata','adBreakRenderer','adSafetyReason','playerAdParams','adPlacements','playerAds','adSlots','adBreakHeartbeatParams','adBreakParams','adPlacementConfig','adBreaks','adBreakServiceRenderer','adFulfillmentContent','adSlotLoggingData'];
 const sponsored=['promotedVideoViewModel','promotedSparklesWebRendererV2','adSlotViewModel','promotedSparklesTextSearchRendererV2','feedAdRenderer','adSlotRenderer','promotedSparklesWebRenderer','promotedVideoRenderer','displayAdRenderer','inFeedAdLayoutRenderer','promotedSparklesTextSearchRenderer','playerLegacyDesktopWatchAdsRenderer','companionSlotRenderer'];
 const parse=JSON.parse;
 const markers=new RegExp([...adKeys,...sponsored,'playerResponse','player_response','raw_player_response'].join('|'));
 function filteredText(raw,depth=0){
  if(typeof raw!=='string'||!markers.test(raw))return raw;
  const prefix=raw.match(/^\s*\)\]\}'[^\n]*\n/)?.[0]||'';
  try{
   const obj=parse(raw.slice(prefix.length));
   if(!obj||typeof obj!=='object')return raw;
   prune(obj,depth);
   return prefix+JSON.stringify(obj);
  }catch(_){return raw}
 }
 function prune(obj,depth=0){
  if(!obj||typeof obj!=='object'||depth>40)return;
  if(Array.isArray(obj)){
   for(let i=obj.length-1;i>=0;i--){
    const item=obj[i],content=item?.richItemRenderer?.content||item?.richSectionRenderer?.content||item;
    if(content&&sponsored.some(k=>Object.prototype.hasOwnProperty.call(content,k)))obj.splice(i,1);
    else prune(item,depth+1);
   }
  }else{
   for(const k of adKeys)if(Object.prototype.hasOwnProperty.call(obj,k))delete obj[k];
   for(const key of ['playerResponse','player_response','raw_player_response','responseContextPlayerResponse','embeddedPlayerResponse']){
    if(typeof obj[key]==='string')obj[key]=filteredText(obj[key],depth+1);
   }
   for(const key of Object.keys(obj))if(key!=='streamingData'&&key!=='videoDetails'&&typeof obj[key]==='object')prune(obj[key],depth+1);
  }
 }
 function clean(v){try{prune(v)}catch(_){}return v}
 JSON.parse=function(input,...rest){
  const value=parse.call(this,input,...rest);
  return typeof input==='string'&&markers.test(input)?clean(value):value;
 };
 for(const key of ['ytInitialPlayerResponse','ytInitialData','ytplayer','ytInitialReelWatchSequenceResponse']){
  try{let data=clean(window[key]);Object.defineProperty(window,key,{configurable:true,enumerable:true,get:()=>data,set:x=>{data=clean(x)}})}catch(_){}
 }
 const relevant=input=>{try{let u=new URL(input?.url||input,location.href);return /(^|\.)(youtube\.com|youtube-nocookie\.com|youtubei\.googleapis\.com)$/.test(u.hostname)&&/^\/(youtubei\/v[0-9]+\/(player|get_watch|next|browse|search|reel|navigation|updated_metadata|guide)|watch|playlist|feed|results)(\/|$)/.test(u.pathname)}catch(_){return false}};
 const nativeJson=Response.prototype.json;
 Response.prototype.json=async function(...args){
  const value=await nativeJson.apply(this,args);
  return relevant(this.url)?clean(value):value;
 };
 const nativeFetch=window.fetch;
 window.fetch=async function(...args){
  let original=await nativeFetch.apply(this,args);
  if(!original.ok||!relevant(args[0]))return original;
  if(/text\/html|video\/|audio\/|protobuf/i.test(original.headers.get('content-type')||''))return original;
  try{
   const body=await original.clone().text();
   const filtered=filteredText(body);
   if(filtered===body)return original;
   const headers=new Headers(original.headers);
   for(const h of ['content-encoding','content-length'])headers.delete(h);
   const updated=new Response(filtered,{headers,status:original.status,statusText:original.statusText});
   Object.defineProperty(updated,'url',{value:original.url});
   return updated;
  }catch(_){return original}
 };
 const proto=XMLHttpRequest.prototype;
 const cache=new WeakMap();
 for(const key of ['responseText','response']){
  const desc=Object.getOwnPropertyDescriptor(proto,key);
  if(!desc?.get||!desc.configurable)continue;
  Object.defineProperty(proto,key,{...desc,get(){
   const raw=desc.get.call(this);
   if(this.readyState!==4||!relevant(this.responseURL))return raw;
   if(this.responseType==='json')return clean(raw);
   if(typeof raw!=='string')return raw;
   const prev=cache.get(this);if(prev?.raw===raw)return prev.value;
   try{let value=filteredText(raw);cache.set(this,{raw,value});return value}catch(_){return raw}
  }});
 }
 // Only use the player's own skip control during an active ad.
 const clicked=new WeakMap();
 function skip(){
  const player=document.querySelector('#movie_player.ad-showing,.html5-video-player.ad-showing,#movie_player.ad-interrupting');
  if(!player)return;
  const button=player.querySelector('button.ytp-skip-ad-button,button.ytp-ad-skip-button,button.ytp-ad-skip-button-modern,.ytp-ad-skip-button-container button,ytm-skip-ad-button-renderer button');
  if(!button||button.disabled||button.getAttribute('aria-disabled')==='true'||!button.getClientRects().length||getComputedStyle(button).visibility!=='visible')return;
  const now=performance.now();
  if(now-clicked.get(button)<1000)return;
  clicked.set(button,now);
  button.click();
 }
 let queued=false;
 new MutationObserver(()=>{
  if(queued)return;
  queued=true;
  setTimeout(()=>{queued=false;skip()},80);
 }).observe(document,{childList:true,subtree:true,attributes:true,attributeFilter:['class','disabled','aria-disabled','hidden','style']});
 skip();
}
if(yt&&options.background&&window===window.top){
 for(const [prop,value] of [['hidden',false],['visibilityState','visible'],['webkitHidden',false]]){
  try{Object.defineProperty(document,prop,{configurable:true,get:()=>value})}catch(_){}
 }
}
function install(){
 if(!document.documentElement||!css)return;
 const s=document.createElement('style');s.textContent=css;document.documentElement.appendChild(s);
}
if(document.documentElement)install();else document.addEventListener('DOMContentLoaded',install,{once:true});
})();
