"""A limited source/packaging regression guard; does not certify Plugin Hub approval."""
from pathlib import Path
import hashlib
import json
import re
import struct
import argparse
from zipfile import ZipFile

if not __debug__:
    raise SystemExit("Run this checker without -O so the assertions execute")
parser = argparse.ArgumentParser()
parser.add_argument('--hub-jar', type=Path, help='Also check the final JAR from the official packager')
args = parser.parse_args()

root = Path(__file__).resolve().parents[1]
runtime = root / 'src/main/java'
# Conservative tripwires for this plugin, not a general Java parser. Keep
# reviewing event handlers, game behaviour and data flows separately.
risky = re.compile(
    r'\b(?:System\.getenv|Thread\.sleep|[\w.]+\.interrupt|LinkBrowser\.open|Desktop\.getDesktop)\s*\('
    r'|\b(?:KeyboardFocusManager|ScriptEventBuilder|HttpURLConnection|URLClassLoader|ProcessBuilder)\b'
    r'|(?:java\.lang\.(?:management|Runtime)|java\.awt\.(?:Robot|Desktop)|java\.net\.http|com\.sun\.jna)\b'
    r'|[.](?:menuAction|invokeMenuAction|runScript|hopToWorld|setCanSendPackets|setVarcStr|dispatchEvent)\s*\('
    r'|\bnew\s+(?:[\w.]+\.)?(?:Gson|GsonBuilder|OkHttpClient(?:\.Builder)?|Robot)\s*\(')
for source in runtime.rglob('*.java'):
    text = source.read_text(encoding='utf-8')
    match = risky.search(text)
    assert not match, f'Unexpected runtime API in {source}: {match.group()}'
    assert not re.search(r'^\s*package\s+net\.runelite\b', text, re.M), source
    assert 'Gamerstay Companion' not in text, f'Old display name in {source}'
    forbidden = re.search(r'java\.lang\.reflect|Class\.forName\s*\(|\.setAccessible\s*\(|new\s+ProcessBuilder\s*\(|Runtime\.getRuntime\s*\(', text)
    assert forbidden is None, f'Forbidden runtime integration in {source}: {forbidden.group()}'
    retired = re.search(
        r'\b(?:addAWTEventListener|getLayeredPane|getSystemClipboard|importBirdhouseSong|playBirdhouseSong)\s*\('
        r'|latest_snapshot\.json|Filepath\.Unchecked|java\.nio\.file\.(?:Files|Path|Paths)\b'
        r'|java\.io\.(?:File|FileReader|FileWriter|FileInputStream|FileOutputStream)\b'
        r'|(?:un)?set(?:RSProfile)?Configuration\s*\(\s*(?:TimeTrackingConfig\.CONFIG_GROUP|"timeTracking")',
        text)
    assert retired is None, f'Review retired runtime integration in {source}: {retired.group()}'
properties = (root / 'runelite-plugin.properties').read_text()
version = re.search(r'^version=(.+)$', properties, re.M).group(1)
assert f"version = '{version}'" in (root / 'build.gradle').read_text()
theme = (root / 'src/main/java/com/ironassistant/CompanionTheme.java').read_text(encoding='utf-8')
assert f'String VERSION = "{version}";' in theme, 'The in-client build number must match the listing.'
assert hashlib.sha256((root / 'gradle/wrapper/gradle-wrapper.jar').read_bytes()).hexdigest() == '2db75c40782f5e8ba1fc278a5574bab070adccb2d21ca5a6e5ed840888448046'
assert 'distributionSha256Sum=5b9c5eb3f9fc2c94abaea57d90bd78747ca117ddbbf96c859d3741181a12bf2a' in (root / 'gradle/wrapper/gradle-wrapper.properties').read_text()

def unique(pairs):
    values = dict(pairs)
    assert len(pairs) == len(values), 'Duplicate JSON key'
    return values


def data(name):
    path = root / 'src/main/resources/com/ironassistant' / (name + '.json')
    return json.loads(path.read_text(encoding='utf-8'), object_pairs_hook=unique)


def point(row):
    if 'destination' in row:
        dest = row['destination']
        assert 0 <= dest['plane'] <= 3 and 0 < dest['x'] < 16384 and 0 < dest['y'] < 16384, row


# Every prerequisite must resolve and no cycle may hide an available step.
catalog = data('roadmap/goals')
visited = set()


def visit(node, path):
    assert node not in path, f'Quest dependency cycle: {path} -> {node}'
    if node in visited:
        return
    quest = catalog['quests'][node]
    assert all(1 <= level <= 99 for level in quest.get('levels', {}).values()), node
    for parent in quest.get('requires', []):
        visit(parent, path + [node])
    visited.add(node)


for goal in catalog['goals']:
    visit(goal, [])
assert len(catalog['goals']) == 17 and len(visited) == len(catalog['quests']) == 121
for key, task in data('tasks/plans').items():
    assert task['id'] == key and task['whyNow'], key
    methods = task.get('methods', [])
    assert len({m['id'] for m in methods}) == len(methods), key
    for row in [task, *methods]:
        point(row)
        article = row.get('wikiUrl', '')
        assert ':' not in article and not article.startswith('/'), article
tracks = data('tasks/milestones')
assert len(tracks) == 13
for skill, track in tracks.items():
    levels = [g['level'] for g in track['goals']]
    assert levels and levels == sorted(set(levels)) and track['fromLevel'] < levels[0] <= levels[-1] <= 99, skill

# Both the route and storage key must identify the same patch. Never invent a missing target.
patches = data('routines/stored/patches')
states = data('routines/stored/states')
produce = data('routines/stored/produce')
assert len(patches) == 23 and patches.keys() == states.keys()
assert sorted(r['contract'] for r in produce.values() if r['contract'] >= 0) == list(range(1, 52))
keys = set()
for rows in patches.values():
    for row in rows:
        key = row['regionId'], row['varbit']
        assert key not in keys, key
        keys.add(key)
        point(row)
assert len(keys) == 107
for kind, ranges in states.items():
    last = -1
    for start, end, crop, state, stage, step in ranges:
        assert last < start <= end <= 255 and crop in produce, (kind, start, crop)
        assert state in {'EMPTY', 'HARVESTABLE', 'DISEASED', 'GROWING', 'DEAD', 'FILLING'}
        assert min(stage, stage + (end - start) * step) >= 0
        last = end

routes = data('slayer/routes')
locations = {row['id'] for row in routes['locations']}
assert len(locations) == len(routes['locations'])
for row in routes['locations']:
    point(row)
for profile in routes['profiles']:
    assert set(profile['locations']) <= locations, profile
for target in data('slayer/targets')['targets']:
    assert len(target['defence']) == 6 and target['npcId'] > 0, target
for rule in data('slayer/equipment')['requirements']:
    assert rule['items'] and all(1 <= level <= 99 for level in rule['levels'].values()), rule
for slots in data('slayer/armour').values():
    assert set(slots) == {'Body', 'Legs', 'Gloves', 'Boots', 'Cape'} and all(slots.values())
styles = {'MELEE', 'RANGED', 'MAGIC'}
assert data('gear/armour').keys() == data('gear/weapons').keys() == styles
for options in data('routines/planting').values():
    assert all(r['seedsPerPatch'] > 0 and 1 <= r['requiredFarmingLevel'] <= 99 for r in options)
for recipe in data('production/recipes').values():
    assert recipe['xp'] > 0 and 1 <= recipe['level'] <= 99 and recipe['secondary']
    if 'herb' in recipe:
        assert recipe['grimy'] and recipe['unfinished']
print('Validated quest prerequisites, goals, farming, production and combat data.')
assert (root / 'src/main/resources/META-INF/quest-helper-NOTICES.txt').is_file()
resources = root / 'src/main/resources'
for path in [*runtime.rglob('*.java'), *resources.rglob('*.json')]:
    assert not re.search(r'\bprotect from (?:melee|magic|missiles)\b', path.read_text(encoding='utf-8'), re.I), (
        f'Review specific combat prayer wording in {path}')
icon = (root / 'icon.png').read_bytes()
assert icon.startswith(b'\x89PNG\r\n\x1a\n') and struct.unpack('>II', icon[16:24]) == (48, 48)
assert icon == (resources / 'com/ironassistant/gamerstay-icon.png').read_bytes()
notices = resources / 'META-INF'
assert (notices / 'runelite-NOTICES.txt').stat().st_size > 0
assert (notices / 'easy-farming-NOTICES.txt').read_text() == (root / 'licenses/easy-farming-LICENSE').read_text()
assert (notices / 'gamerstay-LICENSE.txt').read_text() == (root / 'LICENSE').read_text()
assert (root / 'licenses/quest-helper-LICENSE').read_text().strip() in (notices / 'quest-helper-NOTICES.txt').read_text()
pairs = [line.split('=', 1) for line in properties.splitlines() if line and not line.startswith('#')]
listing = dict(pairs)
assert len(pairs) == len(listing) and all(listing.values()), 'Duplicate or empty plugin property'
assert set(listing) == {'author', 'displayName', 'build', 'plugins', 'description', 'tags', 'version'}
assert listing['build'] == 'standard' and listing['author'] == 'Gamerstay'
assert listing['displayName'] == 'Gamerstay Assistant'
assert (root / 'README.md').read_text(encoding='utf-8').splitlines()[0].endswith(listing['displayName'])
entry = listing['plugins'].replace('.', '/')
plugin = (root / 'src/main/java' / (entry + '.java')).read_text(encoding='utf-8')
internal = 'gamerstay-companion'
for field, value in [('internalName', internal), ('name', listing['displayName']), ('description', listing['description'])]:
    assert f'{field} = "{value}"' in plugin, f'Mismatched {field}'
tags = re.search(r'^\s*tags\s*=\s*\{([^}]*)\}', plugin, re.M)
assert tags and re.findall(r'"([^"]+)"', tags.group(1)) == listing['tags'].split(','), 'Mismatched plugin tags'
assert not any(resources.rglob('*.class'))
assert not (resources / 'runelite_plugin.json').exists(), 'Only the packager writes the listing stub'

if args.hub_jar:
    with ZipFile(args.hub_jar) as jar:
        assert jar.testzip() is None
        names = jar.namelist()
        assert len(names) == len(set(names))
        assert entry + '.class' in names
        expected = {str(p.relative_to(resources).as_posix()):p for p in resources.rglob('*') if p.is_file()}
        for name, source in expected.items():
            assert jar.read(name) == source.read_bytes(), f'Bundled file differs from source: {name}'
        for name in names:
            if name.endswith('/'):
                continue
            if name.endswith('.class'):
                assert name.startswith('com/ironassistant/') and not name.endswith('Test.class'), name
                assert struct.unpack('>H', jar.read(name)[6:8])[0] <= 55, f'Not Java 11: {name}'
            else:
                assert name in expected or name in ('META-INF/MANIFEST.MF', 'runelite_plugin.json'), name
        stub = json.loads(jar.read('runelite_plugin.json'))
        assert stub['internalName'] == internal
        for key in ('displayName', 'version', 'author', 'description', 'tags', 'plugins'):
            value = listing[key].split(',') if key in ('tags', 'plugins') else listing[key]
            assert stub[key] == value, f'Mismatched packaged {key}'
        print(f"Checked official packager output: {len(expected)} source resources and listing metadata.")
print('Source and packaging checks passed. Plugin Hub review is still required.')
