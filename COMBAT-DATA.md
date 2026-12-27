# Slayer combat data — v0.17

## Sources and scope
Audited on 2026-09-26. The original 40 representative target records in `SlayerTarget.java` come from the factual NPC data published for the [OSRS Wiki DPS calculator](https://github.com/weirdgloop/osrs-dps-calc), specifically [monsters.json](https://raw.githubusercontent.com/weirdgloop/osrs-dps-calc/main/cdn/json/monsters.json). The inspected file's SHA-256 is `ec38284c4651cf76a568b5e95cd11cc942e2077d901d20041f770e56460dbca2`. All selected elemental percentages and six physical defence bonuses were compared with that snapshot.

Spell access and rune costs were checked against the OSRS Wiki's [combat spells](https://oldschool.runescape.wiki/w/Combat_spells), [Standard spellbook](https://oldschool.runescape.wiki/w/Standard_spellbook), [Ancient Magicks](https://oldschool.runescape.wiki/w/Ancient_Magicks), [elemental weakness](https://oldschool.runescape.wiki/w/Elemental_weakness), [Magic Dart](https://oldschool.runescape.wiki/w/Magic_Dart), [Iban Blast](https://oldschool.runescape.wiki/w/Iban_Blast) and [combination rune](https://oldschool.runescape.wiki/w/Combination_rune) references. RuneLite's equipment stats and existing known gear-requirement checks remain the equipment inputs.

Selected factual values are bundled; no calculator implementation was copied and no runtime web requests were added. The suggestion algorithm is an independently written planning heuristic, not the Wiki's DPS engine.

## Supported spell planning
| Family | Access used | Supply handling |
|---|---|---|
| Standard elemental | Current Standard spellbook; 20 Strike/Bolt/Blast/Wave/Surge spells; current Magic capped at base level | Highest unlocked tier with observed runes for the chosen target element; otherwise show an unfunded unlocked option |
| Ancient area options | Desert Treasure I, Ancient spellbook; Smoke Burst 62, Ice Burst 70, Ice Barrage 94 | Explicit rune costs; presented as a multicombat grouping option |
| Magic Dart | Standard, 50 Magic, 55 Slayer, supported Slayer's staff; retained for Turoth/Kurask | 4 mind + 1 death; enhanced staff charges still need checking |
| Iban Blast | Standard, Underground Pass, 50 Magic, Iban's staff | 5 fire + 1 death; staff charges unverified |
| Powered attacks | Supported tridents, warped sceptre, sanguinesti staff, Tumeken's shadow; known level checks | Spellbook independent; charges unverified |

Standard elemental base damage scales to the highest unlocked elemental spell **within the same tier**. Only a matching Standard elemental spell gets the target's elemental preference weight. Ancient ice/smoke, Iban Blast, Magic Dart and powered attacks are not treated as elemental spells based on their names or rune costs. Exact max hits and DPS are not presented.

Loose rune IDs are counted from inventory/equipment and the last bank scan. Noted runes do not become carried casts. Group Storage, rune pouch contents and tome pages are not counted. The proposed staff alone can supply infinite elemental runes; owning another staff elsewhere is insufficient. Combination runes supply both elements in one cast. The supported spells consume at most two elemental types, and their capacities are limited by all required rune types.

The stock cast count assumes equipping the proposed weapon. The carried count uses carried loose runes with that proposed weapon; it does not claim the weapon is currently equipped. Bank stock may be stale. Temporary level boosts are not assumed, while observed Magic drains restrict spell access. Membership, actual autocast support, charges and setup-specific effects still need checking.

## What the style suggestion means
The existing level/equipment/task-effect weighting compares usable owned setups. A missing audited weapon, required shield or compatible ammo excludes that setup when a complete alternative exists. The new spell checks similarly prevent a known-inaccessible or unfunded spell setup from winning through an elemental-staff name bonus. Powered weapons may remain candidates with an explicit charge check.

Lowest defence bonuses help choose an attack type; they are not a DPS result. Attack speed, accuracy, strength, actual weapon modes, enemy levels, prayers, specials and special equipment effects can change the best setup. Melee advice asks for the preferred type only if the weapon offers it. Ranged light/standard/heavy refers to projectile/weapon categories, not the Accurate/Rapid/Longrange attack buttons.

Targets are selected manually and remembered per character/task type. They are not inferred from your location. A default representative is shown until changed; bosses, superiors and unlisted variants may differ. Unknown tasks retain conservative, explicitly unaudited guidance.

RC5 adds Brine rat (4501), checked separately against the same [NPC dataset](https://github.com/weirdgloop/osrs-dps-calc/blob/main/cdn/json/monsters.json) on 2026-12-27. The table below includes that additional record.

## Representative targets
| NPC ID | Variant | Element | Lowest melee | Lowest Ranged |
|---|---|---|---|---|
| 4501 | Brine rat | None listed | tied | tied |
| 265 | Blue dragon · Standard | water 50% | stab | heavy |
| 14103 | Blue dragon · Icy (Tapoyauik) | fire 50% | stab | heavy |
| 5878 | Blue dragon · Task-only area | water 50% | stab | heavy |
| 252 | Black dragon · Level 227 | water 50% | stab | heavy |
| 260 | Green dragon · Level 79 | water 50% | stab | heavy |
| 247 | Red dragon · Standard | water 50% | stab | heavy |
| 270 | Bronze dragon · Standard | earth 50% | stab | heavy |
| 272 | Iron dragon · Standard | earth 50% | stab | heavy |
| 274 | Steel dragon · Level 246 | earth 50% | stab | heavy |
| 2075 | Fire giant · Level 86 | water 100% | stab | tied |
| 7252 | Fire giant · Level 104 | water 100% | slash / crush | tied |
| 104 | Hellhound · Level 122 | water 50% | tied | tied |
| 3133 | Hellhound · God Wars Dungeon | None listed | tied | tied |
| 484 | Bloodveld · Normal | None listed | tied | tied |
| 7276 | Mutated Bloodveld | None listed | tied | tied |
| 412 | Gargoyle · Upstairs | earth 40% | crush | heavy |
| 2916 | Waterfiend · Normal | earth 100% | crush | heavy |
| 2005 | Lesser demon · Level 82 | water 40% | tied | tied |
| 2025 | Greater demon · Level 92 | water 40% | tied | tied |
| 240 | Black demon · Level 172 | water 40% | tied | tied |
| 7243 | Black demon · Level 178 | water 40% | tied | tied |
| 423 | Dust devil · Smoke Dungeon | air 35% | tied | tied |
| 8 | Nechryael · Normal | None listed | tied | tied |
| 7278 | Greater Nechryael · Regular | None listed | tied | tied |
| 2 | Aberrant spectre | air 50% | tied | standard |
| 7279 | Deviant spectre | air 30% | tied | heavy |
| 414 | Banshee | air 30% | tied | tied |
| 7272 | Twisted Banshee | air 25% | tied | tied |
| 406 | Cave crawler · Standard | None listed | crush | tied |
| 13800 | Cave crawler · Icy | fire 50% | crush | tied |
| 419 | Cockatrice | None listed | crush | tied |
| 417 | Basilisk | earth 40% | crush | tied |
| 433 | Pyrefiend · Level 43 | water 100% | tied | tied |
| 421 | Rockslug · Adult | earth 25% | tied | tied |
| 2514 | Ankou · Level 75 | air 40% | tied | tied |
| 955 | Kalphite Worker | fire 40% | crush | tied |
| 958 | Kalphite Soldier · Task-only cave | fire 40% | crush | standard |
| 960 | Kalphite Guardian | fire 40% | crush | standard |
| 430 | Turoth · Baby | None listed | stab | tied |
| 410 | Kurask · Normal | None listed | stab | tied |


## v0.20.0-alpha1 equipment requirement corrections

- Dragon hunter lance: 78 Attack (previously grouped with 70-Attack weapons). Barbarian Training is explicitly left for checking because this account snapshot does not observe all training stages.
- Emberlight: 77 Attack; Arclight remains 75 Attack.
- A basic staff of water has no Magic/Attack level requirement; spell eligibility remains checked separately.

Sources checked 2026-09-29:
https://oldschool.runescape.wiki/w/Attack/Weapons_table
https://oldschool.runescape.wiki/w/Emberlight
https://oldschool.runescape.wiki/w/Elemental_staves
