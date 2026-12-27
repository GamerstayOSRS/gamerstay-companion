"""Offline, deterministic conversion of the pinned Quest Helper export. No network access."""
import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
HERE = Path(__file__).resolve().parent
SOURCE = '75b623a6bc14237831fddc10b44765c0910a4eb0'


def positive_ids(row):
    return sorted({i for i in row.get('ids', []) if i > 0} |
                  {i for child in row.get('children', []) for i in positive_ids(child)})


def describe(row):
    children = row.get('children', [])
    if children:
        joiner = ' OR ' if row['kind'] == 'OR' else ' + '
        return '(' + joiner.join(describe(c) for c in children) + ')'
    qty = row['quantity']
    return row['name'] + (' ×' + str(qty) if qty > 1 else '')


def flatten(row, consumed=True, force_check=None):
    # Keep the supply and its IDs, not tactical prayer advice from the source.
    if row['name'] == 'Prayer potions for Protect from Melee':
        row = dict(row, name='Prayer potions')
    conditional = row.get('condition') not in (None, 'ManualRequirement')
    if row['kind'] == 'AND' and not conditional and not force_check:
        return [r for child in row['children']
                for r in flatten(child, consumed and row['consumed'])]
    check = force_check or conditional or row['kind'] != 'ITEM' or row['charged'] \
        or row['type'] != 'ItemRequirement' or row['quantity'] <= 0 \
        or not positive_ids(row) or re.search(r'\bor\b', row['name'], re.I)
    note = row.get('tooltip', '')
    if row.get('children'):
        note = describe(row) + ('. ' + note if note else '')
    if force_check:
        note = force_check + (' ' + note if note else '')
    elif row['charged']:
        note = 'Check the number of charges, not the number of items. ' + describe(row) + '. ' + note
    elif conditional:
        note = 'Depends on your progress or chosen route; check before gathering. ' + note
    elif row['type'] != 'ItemRequirement' and not row.get('children'):
        note = 'Check unlocks, stored keys, followers or teleport alternatives in your walkthrough. ' + note
    return [dict(name=row['name'], quantity=0 if check else row['quantity'],
                 consumed=consumed and row['consumed'], check=bool(check),
                 ids=positive_ids(row), note=note.strip(), wiki=row.get('wiki', ''))]


def main():
    raw = json.loads((HERE / 'export.json').read_text())
    assert not raw['errors'], raw['errors']
    # This mapping is checked in, avoiding a dependency on a Quest Helper checkout at build time.
    mapping = json.loads((HERE / 'quest-map.json').read_text())
    order = {q: i for i, q in enumerate(raw['order'])}
    quests = {}
    for source in raw['quests']:
        helper = source['helperId']
        if helper not in mapping:
            continue  # Balloon routes and Knight Waves have no public RuneLite quest state.
        quest_id = mapping[helper]
        entry = quests.setdefault(quest_id, dict(id=quest_id, order=order.get(helper, 10000), required=[], recommended=[]))
        entry['order'] = min(entry['order'], order.get(helper, 10000))
        required = source['required']
        if 'alternateRequired' in source:
            other = source['alternateRequired']
            common = [r for r in required if r in other]
            branches = [r for r in required + other if r not in common]
            required = common
            # The gang selection is intentionally not guessed from a blank exported account.
            for r in branches:
                entry['required'].extend(flatten(r, force_check="Gang-specific supplies: use only your Heroes' Quest gang's requirements."))
        for field, rows in [('required', required), ('recommended', source['recommended'])]:
            for row in rows:
                # These three hide conditions are dialogue-based hand-in flags, not optional routes.
                # The runtime explicitly shows whole-quest budgets, so all three remain required.
                if helper == 'COOKS_ASSISTANT' and field == 'required':
                    row = dict(row, condition='ManualRequirement')
                override = None
                if helper.startswith('SHIELD_OF_ARRAV_'):
                    override = 'Phoenix Gang route only; Black Arm Gang has different steps.'
                if helper == 'HEROES_QUEST' and 'Dusty key' in row['name']:
                    override = 'Needed for the lower-Agility route; 70 Agility can bypass it.'
                entry[field].extend(flatten(row, force_check=override))
        for field in ('required', 'recommended'):
            entry[field] = list({json.dumps(r, sort_keys=True): r for r in entry[field]}.values())
    output = dict(schema=1, sourceCommit=SOURCE, sourceVersion='4.17.1',
                  quests=sorted(quests.values(), key=lambda q: (q['order'], q['id'])))
    target = ROOT / 'src/main/resources/com/ironassistant/questitems/catalog.json'
    target.write_text(json.dumps(output, ensure_ascii=False, indent=2) + '\n', encoding='utf-8')
    print(f"{len(quests)} quest/stage entries; {sum(len(q['required']) for q in quests.values())} required rows")


if __name__ == '__main__':
    main()
