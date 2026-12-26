"""Convert the pinned offline export to the runtime whole-tier catalogue."""
from pathlib import Path
import json
import re

root = Path(__file__).resolve().parents[2]
data = json.loads(Path(__file__).with_name('export.json').read_text(encoding='utf-8'))
assert data['schema'] == 1 and len(data['diaries']) == 48
for diary in data['diaries']:
    diary['region'] = diary['name'].rsplit(' ', 2)[0]
    diary['tier'] = diary['id'].rsplit('_', 1)[1].title()
    for requirement in diary['requirements']:
        requirement['text'] = re.sub('<[^>]+>', '', requirement['text'])
        if requirement['type'] == 'quest' and requirement['gameId'] < 0:
            requirement['type'] = 'check'
    diary['rewards'] = [re.sub('<[^>]+>', '', text) for text in diary['rewards']]
target = root / 'src/main/resources/com/ironassistant/diary/catalog.json'
target.parent.mkdir(parents=True, exist_ok=True)
target.write_text(json.dumps(data, ensure_ascii=False, indent=2) + '\n', encoding='utf-8')
print('Built 48 diary tiers.')
