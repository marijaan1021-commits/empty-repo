#!/usr/bin/env python3
"""
Probe page + server for browser KeyboardEvent observation.

Serves two pages:
  /probe  - a text field plus a live log of every DOM KeyboardEvent
  /clip   - the clipboard/shortcut test page (select-all / copy / paste)

Every event is POSTed back to the server as one JSON line, so the shell
can read the browser-observed properties without touching the screen.

TASK 17/18 instrument.
"""
import json
import sys
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

PORT = int(sys.argv[1]) if len(sys.argv) > 1 else 8765

PROBE_HTML = """<!doctype html><html><head><meta charset=utf-8>
<meta name=viewport content="width=device-width,initial-scale=1">
<title>Key probe</title>
<style>
body{font:13px system-ui;margin:8px;background:#fff;color:#111}
input,textarea{width:100%;font:16px monospace;padding:6px;box-sizing:border-box}
#log{font:11px monospace;background:#111;color:#0f0;padding:6px;
     height:200px;overflow:auto;white-space:pre-wrap}
</style></head><body>
<h3>Key probe</h3>
<input id=f placeholder="tap here">
<input id=d placeholder="paste target">
<div id=log></div>
<script>
const log=document.getElementById('log');
const f=document.getElementById('f'), d=document.getElementById('d');

function post(o){
  o.kind = o.kind || 'event';
  try{
    fetch('/ev',{method:'POST',headers:{'Content-Type':'application/json'},
                 body:JSON.stringify(o)}).catch(()=>{});
  }catch(e){}
}

const PROPS=['key','code','keyCode','which','charCode','ctrlKey','shiftKey',
             'altKey','metaKey','isTrusted','isComposing','repeat','location'];

function onEv(type){
  return function(e){
    const o={kind:type, target:e.target.id||e.target.tagName};
    for(const p of PROPS){
      try{ if(p in e) o[p]=e[p]; }catch(err){}
    }
    try{
      const el=document.activeElement;
      if(el && (el.tagName==='INPUT'||el.tagName==='TEXTAREA')){
        o.selStart=el.selectionStart; o.selEnd=el.selectionEnd;
        o.srcVal=el.value; o.dstVal=d.value;
      }
    }catch(err){}
    log.textContent += type+' '+JSON.stringify(o)+'\\n';
    log.scrollTop=log.scrollHeight;
    post(o);
    setTimeout(reportValue,0);
  };
}

// The value of both fields after every event - this is what proves that
// the character was actually INSERTED (and only once).
function reportValue(){
  post({kind:'field', srcVal:f.value, dstVal:d.value});
}
for(const el of [f,d]) el.addEventListener('input',reportValue);

for(const t of ['keydown','keyup','keypress']){
  document.addEventListener(t,onEv(t),true);
}
document.addEventListener('copy',e=>{
  const o={kind:'copy',data:(e.clipboardData&&e.clipboardData.getData('text'))||'',
           srcVal:f.value};
  log.textContent+='copy '+JSON.stringify(o)+'\\n'; post(o);
},true);
document.addEventListener('cut',e=>{
  const o={kind:'cut',data:(e.clipboardData&&e.clipboardData.getData('text'))||''};
  log.textContent+='cut '+JSON.stringify(o)+'\\n'; post(o);
},true);
document.addEventListener('paste',e=>{
  const o={kind:'paste',data:(e.clipboardData&&e.clipboardData.getData('text'))||''};
  log.textContent+='paste '+JSON.stringify(o)+'\\n'; post(o);
  setTimeout(reportValue,50);
},true);

window.addEventListener('load',()=>post({kind:'page_loaded'}));
</script></body></html>"""

CLIP_HTML = """<!doctype html><html><head><meta charset=utf-8>
<meta name=viewport content="width=device-width,initial-scale=1">
<title>Clip test</title>
<style>
body{font:13px system-ui;margin:8px}
input{width:100%;font:16px monospace;padding:6px;box-sizing:border-box;margin-bottom:6px}
#log{font:11px monospace;background:#111;color:#0f0;padding:6px;
     height:180px;overflow:auto;white-space:pre-wrap}
</style></head><body>
<h3>Clip test</h3>
<input id=src value="SELECTME">
<input id=dst value="">
<div id=log></div>
<script>
const log=document.getElementById('log');
const src=document.getElementById('src'), dst=document.getElementById('dst');
function post(o){o.kind=o.kind||'event';
  try{fetch('/ev',{method:'POST',headers:{'Content-Type':'application/json'},
        body:JSON.stringify(o)}).catch(()=>{});}catch(e){}}
const PROPS=['key','code','keyCode','which','charCode','ctrlKey','shiftKey',
             'altKey','metaKey','isTrusted','isComposing','repeat','location'];
function snap(tag){
  const o={kind:tag,srcVal:src.value,dstVal:dst.value,
           selStart:src.selectionStart,selEnd:src.selectionEnd};
  post(o);
  log.textContent+=tag+' '+JSON.stringify(o)+'\\n'; log.scrollTop=log.scrollHeight;
  return o;
}
function onEv(type){
  return function(e){
    const o={kind:type,target:e.target.id};
    for(const p of PROPS){try{if(p in e)o[p]=e[p];}catch(err){}}
    o.srcVal=src.value; o.dstVal=dst.value;
    try{o.selStart=src.selectionStart;o.selEnd=src.selectionEnd;}catch(err){}
    log.textContent+=type+' '+JSON.stringify(o)+'\\n'; log.scrollTop=log.scrollHeight;
    post(o);
  };
}
for(const t of ['keydown','keyup','keypress'])
  document.addEventListener(t,onEv(t),true);
document.addEventListener('copy',e=>{
  const o={kind:'copy',data:(e.clipboardData&&e.clipboardData.getData('text'))||''};
  log.textContent+='copy '+JSON.stringify(o)+'\\n'; post(o);
},true);
document.addEventListener('cut',e=>{
  const o={kind:'cut',data:(e.clipboardData&&e.clipboardData.getData('text'))||''};
  log.textContent+='cut '+JSON.stringify(o)+'\\n'; post(o);
},true);
document.addEventListener('paste',e=>{
  const o={kind:'paste',data:(e.clipboardData&&e.clipboardData.getData('text'))||''};
  log.textContent+='paste '+JSON.stringify(o)+'\\n'; post(o);
  setTimeout(()=>snap('after_paste'),50);
},true);
window.addEventListener('load',()=>post({kind:'page_loaded'}));
</script></body></html>"""


class H(BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"

    def log_message(self, *a):
        pass

    def _send(self, code, ctype, body):
        self.send_response(code)
        self.send_header("Content-Type", ctype)
        self.send_header("Content-Length", str(len(body)))
        self.send_header("Cache-Control", "no-store")
        self.end_headers()
        self.wfile.write(body)

    def do_GET(self):
        if self.path.startswith("/probe"):
            self._send(200, "text/html; charset=utf-8", PROBE_HTML.encode())
        elif self.path.startswith("/clip"):
            self._send(200, "text/html; charset=utf-8", CLIP_HTML.encode())
        else:
            self._send(404, "text/plain", b"not found")

    def do_POST(self):
        n = int(self.headers.get("Content-Length", 0) or 0)
        raw = self.rfile.read(n) if n else b"{}"
        try:
            obj = json.loads(raw.decode("utf-8", "replace"))
        except Exception:
            obj = {"kind": "bad"}
        line = json.dumps(obj, sort_keys=True)
        sys.stdout.write("EV " + line + "\n")
        sys.stdout.flush()
        self._send(200, "application/json", b'{"ok":true}')


if __name__ == "__main__":
    print(f"probe server on 0.0.0.0:{PORT}", flush=True)
    ThreadingHTTPServer(("0.0.0.0", PORT), H).serve_forever()
