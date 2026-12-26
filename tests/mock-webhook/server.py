#!/usr/bin/env python3
"""Local-only Discord-compatible verification fixture; never a real Discord receiver."""
import argparse
import json
import threading
import time
from datetime import datetime, timezone
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import urlsplit
p=argparse.ArgumentParser(); p.add_argument('--port',type=int,default=0); p.add_argument('--records',required=True); p.add_argument('--ready',required=True); args=p.parse_args()
lock=threading.Lock()
class Handler(BaseHTTPRequestHandler):
    def log_message(self, *args): pass
    def do_POST(self):
        length=int(self.headers.get('Content-Length','0'))
        if length > 20000: self.send_error(413); return
        raw=self.rfile.read(length)
        try: data=json.loads(raw)
        except (ValueError,UnicodeDecodeError): data=None
        code={'/204':204,'/400':400,'/429':429,'/500':500,'/slow':204}.get(urlsplit(self.path).path,404)
        record={'receivedAt':datetime.now(timezone.utc).isoformat(),'contentType':self.headers.get('Content-Type'), 'path':self.path,'responseStatus':code,'payload':data}
        with lock:
            with open(args.records,'a',encoding='utf-8') as f: f.write(json.dumps(record,ensure_ascii=False)+'\n'); f.flush()
        if urlsplit(self.path).path=='/slow': time.sleep(1.5)
        try:
            self.send_response(code)
            if code==429: self.send_header('Retry-After','1')
            self.end_headers()
        except (BrokenPipeError,ConnectionResetError): pass
server=ThreadingHTTPServer(('127.0.0.1',args.port),Handler)
Path(args.ready).write_text(str(server.server_address[1]))
server.serve_forever(poll_interval=0.1)
