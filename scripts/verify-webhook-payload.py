#!/usr/bin/env python3
import json
import sys
from datetime import datetime
p=json.load(open(sys.argv[1],encoding='utf-8'))
assert p['allowed_mentions']['parse']==[]
e=p['embeds'][0]
assert e['color']==16711680 and e['title']=='ERROR — order-service'
assert 'Lỗi DB' in e['description']
assert datetime.fromisoformat(e['timestamp'].replace('Z','+00:00')).tzinfo
fields={f['name']:f['value'] for f in e['fields']}
assert fields['Level']=='ERROR' and fields['Logger'].startswith('com.example.loggingdemo.')
assert len(e['description']) <= 1000
print('Payload validation passed')
