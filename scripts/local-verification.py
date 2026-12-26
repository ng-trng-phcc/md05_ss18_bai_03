#!/usr/bin/env python3
"""Real loopback HTTP integration checks; no real Discord URL is read or used."""
import datetime as dt
import json
import os
import socket
import subprocess
import tempfile
import time
import urllib.error
import urllib.request
import uuid
from pathlib import Path

root=Path(__file__).resolve().parent.parent; out=root/'docs/evidence'; out.mkdir(parents=True,exist_ok=True)
jar=root/'target/logging-profile-demo.jar'
def save(name,obj): (out/name).write_text(json.dumps(obj,ensure_ascii=False,indent=2)+'\n')
def port():
    with socket.socket() as s: s.bind(('127.0.0.1',0)); return s.getsockname()[1]
def wait_for(fn, seconds=12):
    end=time.monotonic()+seconds
    while time.monotonic()<end:
        result=fn()
        if result: return result
        time.sleep(.05)
    raise AssertionError('timed out waiting for expected evidence')
def call(url,post=False):
    request=urllib.request.Request(url, data=b'' if post else None, method='POST' if post else 'GET')
    try: response=urllib.request.urlopen(request,timeout=3)
    except urllib.error.HTTPError as exc: response=exc
    with response: return response.status,{k.lower():v for k,v in response.headers.items()},json.loads(response.read())
def stop(process):
    if process and process.poll() is None:
        start=time.monotonic(); process.terminate()
        try: process.wait(timeout=8)
        except subprocess.TimeoutExpired: process.kill(); process.wait(); raise AssertionError('shutdown exceeded bound')
        return round(time.monotonic()-start,3)
    return 0
with tempfile.TemporaryDirectory(prefix='ss18-ex03-') as temp:
    temp=Path(temp); records=temp/'records.ndjson'; ready=temp/'ready'
    mock=subprocess.Popen(['python3',str(root/'tests/mock-webhook/server.py'),'--records',str(records),'--ready',str(ready)],stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL)
    app=None; sink=None
    def all_records(): return [json.loads(x) for x in records.read_text().splitlines()] if records.exists() else []
    def count(): return len(all_records())
    try:
        wait_for(lambda: ready.exists() and mock.poll() is None)
        mockport=int(ready.read_text())
        def start(name,enabled=True,path='/204',timeout=1200,external_port=None):
            global app,sink
            ap,mp=port(),port()
            while mp==ap: mp=port()
            logfile=out/(name+'-console.log'); sink=logfile.open('w')
            env={k:v for k,v in os.environ.items() if not k.startswith('DISCORD_')}
            env.update(DISCORD_ALERTS_ENABLED=str(enabled).lower(),DISCORD_WEBHOOK_TEST_MODE='true',
                       DISCORD_WEBHOOK_URL=f'http://127.0.0.1:{external_port or mockport}{path}?sentinel=SS18_FAKE_SECRET_SENTINEL',
                       DISCORD_WEBHOOK_REQUEST_TIMEOUT_MS=str(timeout),DISCORD_WEBHOOK_CONNECT_TIMEOUT_MS='500')
            logdir=temp/name; logdir.mkdir()
            cmd=['java','-jar',str(jar),'--spring.profiles.active=prod',f'--server.port={ap}',f'--management.server.port={mp}',
                 f'--demo.rotation.log-dir={logdir}','--demo.startup-probe.enabled=false',
                 '--logging.level.com.example.loggingdemo.controller.NotificationTestController=TRACE']
            app=subprocess.Popen(cmd,cwd=root,env=env,stdout=sink,stderr=subprocess.STDOUT)
            def healthy():
                if app.poll() is not None: raise AssertionError('Application exited before ready')
                try: return call(f'http://127.0.0.1:{mp}/actuator/health')[0]==200
                except (OSError,ValueError): return False
            wait_for(healthy,30)
            _,_,identity=call(f'http://127.0.0.1:{ap}/api/verification/instance'); assert identity['pid']==app.pid
            return f'http://127.0.0.1:{ap}',logfile,logdir
        def finish():
            global app,sink
            duration=stop(app); app=None; sink.close(); sink=None; return duration
        def text_has(path,needle): return path.exists() and needle in path.read_text(errors='replace')
        # Disabled: actual error still reaches existing appenders, but no webhook.
        base,log,logdir=start('disabled',False); before=count()
        status,hdr,_=call(base+'/api/notifications/test/error',True); assert status==200
        time.sleep(.4); assert count()==before and text_has(log,'Lỗi DB')
        structured=[json.loads(x) for x in (logdir/'app.log').read_text().splitlines()]
        assert any(e.get('message')=='Lỗi DB' and e.get('level')=='ERROR' for e in structured)
        (out/'disabled-json.log').write_text((logdir/'app.log').read_text())
        disabled={'status':status,'mockRequestsBefore':before,'mockRequestsAfter':count(),'consoleError':True,'jsonError':True}; finish()
        # Success, real lower-severity events and actual HTTP POSTs to the mock receiver.
        base,log,logdir=start('success'); before=count()
        status,_,_=call(base+'/api/notifications/test/levels',True); assert status==200
        time.sleep(.4); assert count()==before
        for level in ('TRACE','DEBUG','INFO','WARN'): assert text_has(log,'NOTIFY_'+level+'_PROBE')
        status,headers,_=call(base+'/api/notifications/test/error',True); request_id=headers['x-request-id']; uuid.UUID(request_id)
        assert status==200; wait_for(lambda:count()>=before+1); wait_for(lambda:text_has(log,'Discord delivery accepted: HTTP 204'))
        first=all_records()[before]; payload=first['payload']; assert first['responseStatus']==204 and first['contentType'].startswith('application/json')
        embed=payload['embeds'][0]; fields={x['name']:x['value'] for x in embed['fields']}
        assert embed['description']=='Lỗi DB' and embed['color']==16711680 and fields['Request ID']==request_id
        assert fields['Level']=='ERROR' and fields['Logger']=='com.example.loggingdemo.controller.NotificationTestController'
        assert payload['allowed_mentions']['parse']==[]
        statuses={'TRACE':0,'DEBUG':0,'INFO':0,'WARN':0,'ERROR':count()-before}; assert statuses['ERROR']==1
        save('mock-webhook-received-payload.json',payload); save('logging-level-filter-results.json',{'observedLowerLevelLogs':True,'requestCounts':statuses,'responseStatus':204})
        status,headers,_=call(base+'/api/notifications/test/exception',True); exception_id=headers['x-request-id']; assert status==500 and exception_id!=request_id
        wait_for(lambda:count()>=before+2); exception=all_records()[before+1]['payload']; exfields={x['name']:x['value'] for x in exception['embeds'][0]['fields']}
        assert exfields['Request ID']==exception_id and 'stack_trace' not in json.dumps(exception) and text_has(log,'Controlled database failure for webhook testing')
        save('exception-notification-payload.json',exception)
        status,_,_=call(base+'/api/notifications/test/escape',True); assert status==200; wait_for(lambda:count()>=before+3)
        escaped=all_records()[before+2]['payload']['embeds'][0]['description']; assert escaped=='Lỗi DB: "kiểm tra" \\ đường dẫn\n dòng mới\t tab'
        assert count()==before+3
        (out/'success-json.log').write_text((logdir/'app.log').read_text())
        json_events=[json.loads(x) for x in (logdir/'app.log').read_text().splitlines()]
        event=next(x for x in json_events if x.get('message')=='Lỗi DB' and x.get('requestId')==request_id)
        assert event['logger_name']==fields['Logger'] and event['level']=='ERROR'
        event_time=dt.datetime.fromisoformat(event['@timestamp']); payload_time=dt.datetime.fromisoformat(embed['timestamp'].replace('Z','+00:00'))
        assert abs((event_time-payload_time).total_seconds())<.002
        received=dt.datetime.fromisoformat(first['receivedAt']); latency_ms=round((received-event_time).total_seconds()*1000,1)
        save('request-id-correlation-results.json',{'errorHeader':request_id,'errorPayload':fields['Request ID'],'exceptionHeader':exception_id,'exceptionPayload':exfields['Request ID'],'eventTimestamp':event['@timestamp'],'payloadTimestamp':embed['timestamp'],'localDeliveryLatencyMs':latency_ms,'escapingVerified':True})
        shutdown=finish(); assert shutdown<8
        failure={}
        for path,needle in [('/500','HTTP 500'),('/400','HTTP 400'),('/429','HTTP 429')]:
            base,log,_=start('status-'+path[1:],path=path); before=count(); status,_,_=call(base+'/api/notifications/test/error',True); assert status==200
            wait_for(lambda:count()>=before+1); wait_for(lambda:text_has(log,needle)); time.sleep(.4)
            assert count()==before+1 and call(base+'/actuator-is-not-here')[0]==404
            assert call(base+'/api/verification/instance')[0]==200
            rec=all_records()[before]; assert rec['responseStatus']==int(path[1:]); failure[path]={'receiverStatus':rec['responseStatus'],'requests':count()-before,'applicationOperational':True,'diagnostic':needle}
            finish()
        save('webhook-failure-verification.json',{'http500':failure['/500'],'http400':failure['/400'],'disabled':disabled})
        save('rate-limit-verification.json',{'http429':failure['/429'],'retryPolicy':'no automatic retry'})
        save('recursive-logging-verification.json',{'http500Requests':failure['/500']['requests'],'http429Requests':failure['/429']['requests'],'additionalRequestsObserved':0})
        base,log,_=start('timeout',path='/slow',timeout=200); before=count(); start_time=time.monotonic()
        status,_,_=call(base+'/api/notifications/test/error',True); response_ms=round((time.monotonic()-start_time)*1000,1)
        assert status==200 and response_ms<1000; wait_for(lambda:count()>=before+1); wait_for(lambda:text_has(log,'Discord delivery failed: timeout'),5); assert count()==before+1
        save('webhook-timeout-verification.json',{'configuredTimeoutMs':200,'mockDelayMs':1500,'applicationResponseMs':response_ms,'diagnostic':'timeout','mockRequests':count()-before}); finish()
        # A socket bound but not listening rejects local connections; keep it reserved until test ends.
        with socket.socket() as blocked:
            blocked.bind(('127.0.0.1',0)); unavailable=blocked.getsockname()[1]
            base,log,_=start('connection-failure',external_port=unavailable); before=count(); status,_,_=call(base+'/api/notifications/test/error',True); assert status==200
            wait_for(lambda:text_has(log,'Discord delivery failed: transport or serialization'),5); assert count()==before and call(base+'/api/verification/instance')[0]==200
            finish()
        failuredoc=json.loads((out/'webhook-failure-verification.json').read_text()); failuredoc['connectionFailure']={'observed':'transport or serialization','applicationOperational':True}; save('webhook-failure-verification.json',failuredoc)
        for logfile in out.glob('*-console.log'):
            assert 'SS18_FAKE_SECRET_SENTINEL' not in logfile.read_text(), 'Webhook secret appeared in diagnostic output'
        real_status=out/'real-discord-delivery-status.txt'
        if not real_status.exists(): real_status.write_text('NOT VERIFIED: no real Discord request in this local run.\n')
        summary=('Disabled configuration: PASS\nTRACE/DEBUG/INFO/WARN suppression: PASS (observed locally)\nERROR mock delivery: PASS (one HTTP 204)\nJSON red embed, Unicode, escaping, MDC, exception: PASS\nHTTP 400, 500, 429 and connection failure isolation: PASS\nTimeout and asynchronous response: PASS\nNo recursive retry observed: PASS\nBounded appender shutdown: PASS\nSynthetic webhook secret absent from console logs: PASS\nReal Discord delivery: not tested in this local run; see separate status evidence\n')
        (out/'verification-summary.txt').write_text(summary); print(summary,end='')
    finally:
        if app: stop(app)
        if sink: sink.close()
        stop(mock)
